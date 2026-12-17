//! A saved preference isn't proof that we changed a shared sysfs node.
use super::*;
use anyhow::ensure;

const THERMAL_OWNER: &str = "tuning.thermal.owner";
const BYPASS_OWNER: &str = "tuning.bypass.owner";

fn boot_id() -> Result<String> {
    read_node(Path::new("/proc/sys/kernel/random/boot_id"))
        .filter(|id| !id.is_empty())
        .context("missing boot ID")
}

fn record(name: &str) -> Option<String> {
    let data = read_node(&config_path().with_file_name(name))?;
    let (id, value) = data.split_once('\n')?;
    (id == boot_id().ok()?).then(|| value.to_owned())
}

fn forget(name: &str) -> Result<()> {
    match fs::remove_file(config_path().with_file_name(name)) {
        Err(err) if err.kind() != std::io::ErrorKind::NotFound => Err(err.into()),
        _ => Ok(()),
    }
}

pub(super) fn write_verified(node: &Path, value: i32) -> Result<()> {
    if read_i32(node) == Some(value) {
        return Ok(());
    }
    fs::write(node, value.to_string()).with_context(|| format!("write {}", node.display()))?;
    ensure!(
        read_i32(node) == Some(value),
        "{} did not accept {value}",
        node.display()
    );
    Ok(())
}

pub(super) fn bypass_owned(node: &Path) -> bool {
    record(BYPASS_OWNER).is_some_and(|path| Path::new(&path) == node)
}

pub(super) fn bypass(node: &Path, enabled: bool) -> Result<()> {
    let _lock = config::lock("tuning.charger.lock")?;
    let current = read_i32(node).context("cannot read input_suspend")?;
    ensure!(
        matches!(current, 0 | 1),
        "unknown input_suspend value {current}"
    );
    if !enabled {
        if bypass_owned(node) {
            write_verified(node, 0)?;
            forget(BYPASS_OWNER)?;
        }
        return Ok(());
    }
    if current == 1 {
        ensure!(
            bypass_owned(node),
            "input already suspended by another controller"
        );
        return Ok(());
    }
    let data = format!("{}\n{}", boot_id()?, node.display());
    write_verified(node, 1)?;
    if let Err(err) = config::replace(&config_path().with_file_name(BYPASS_OWNER), &data) {
        write_verified(node, 0).context("cannot undo unrecorded bypass")?;
        return Err(err);
    }
    Ok(())
}

pub(super) fn set_global(node: &Path, index: i32) -> Result<()> {
    let _lock = config::lock("tuning.thermal.lock")?;
    ensure!(
        index >= 0 && profile_name(index).is_some(),
        "invalid profile {index}"
    );
    write_verified(node, index)?;
    forget(THERMAL_OWNER)
}

pub(super) fn has_override() -> bool {
    record(THERMAL_OWNER).is_some()
}

fn saved_override(node: &Path) -> Option<(i32, i32)> {
    let data = record(THERMAL_OWNER)?;
    let (path, values) = data.split_once('\n')?;
    if Path::new(path) != node {
        return None;
    }
    let (baseline, applied) = values.split_once(':')?;
    Some((baseline.parse().ok()?, applied.parse().ok()?))
}

// Hold the original baseline across A -> B, but never restore over a vendor change.
pub(super) fn thermal(config: &Config, target: Option<i32>) -> Result<()> {
    let _lock = config::lock("tuning.thermal.lock")?;
    let node = thermal_node(config).context("thermal node unavailable")?;
    let current = read_i32(&node).context("cannot read thermal profile")?;
    let baseline = match saved_override(&node) {
        Some((_, applied)) if current != applied => {
            forget(THERMAL_OWNER)?;
            return Ok(());
        }
        Some((original, _)) => original,
        None if target.is_none() => return forget(THERMAL_OWNER),
        None => current,
    };
    let next = target.unwrap_or(baseline);
    if next == baseline {
        write_verified(&node, baseline)?;
        return forget(THERMAL_OWNER);
    }
    if next == current {
        return Ok(());
    }
    ensure!(baseline >= 0, "invalid thermal baseline {baseline}");
    let data = format!("{}\n{}\n{baseline}:{next}", boot_id()?, node.display());
    write_verified(&node, next)?;
    if let Err(err) = config::replace(&config_path().with_file_name(THERMAL_OWNER), &data) {
        write_verified(&node, current).context("cannot undo unrecorded thermal override")?;
        return Err(err);
    }
    info!("per-app thermal profile {next} applied");
    Ok(())
}

pub(super) fn charge_current(ua: u64) -> Result<()> {
    ensure!(
        (CHARGE_CURRENT_MIN_UA..=CHARGE_CURRENT_LIMIT_UA).contains(&ua),
        "invalid charge current {ua}"
    );
    write_verified(Path::new(CHARGE_CURRENT_MAX), ua as i32)
}

pub(super) fn writable(enabled: bool) -> Result<()> {
    let node = Path::new(CHARGE_CURRENT_MAX);
    let mut mode = fs::metadata(node)?.permissions();
    let bits = mode.mode();
    mode.set_mode(if enabled { bits | 0o200 } else { bits & !0o222 });
    fs::set_permissions(node, mode)?;
    ensure!(
        is_node_writable(node) == enabled,
        "charge permissions not applied"
    );
    Ok(())
}
