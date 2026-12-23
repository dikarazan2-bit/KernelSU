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
    write_verified_mode(node, value, false)
}

/// Unlock (644), write, re-lock (444) around the write when `lock` is set
/// (thermal node: stops the vendor HAL undoing the value).
pub(super) fn write_verified_mode(node: &Path, value: i32, lock: bool) -> Result<()> {
    if read_i32(node) == Some(value) {
        return Ok(());
    }
    if lock {
        let _ = fs::set_permissions(node, fs::Permissions::from_mode(0o644));
    }
    let written = fs::write(node, value.to_string())
        .with_context(|| format!("write {}", node.display()));
    if lock {
        let _ = fs::set_permissions(node, fs::Permissions::from_mode(0o444));
    }
    written?;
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
        // Always drive the node back to resumed: a stale/missing owner
        // record must not leave charging suspended while reporting success.
        write_verified(node, 0)?;
        if bypass_owned(node) {
            forget(BYPASS_OWNER)?;
        }
        return Ok(());
    }
    if current == 1 {
        if bypass_owned(node) {
            return Ok(());
        }
        // Suspended by someone else, but the user explicitly asked for
        // bypass: adopt ownership instead of erroring out (the manager
        // reconciles this as the toggle "bouncing back" to off).
        warn!("input already suspended; adopting bypass ownership");
    }
    let data = format!("{}\n{}", boot_id()?, node.display());
    if current == 0 {
        write_verified(node, 1)?;
    }
    if let Err(err) = config::replace(&config_path().with_file_name(BYPASS_OWNER), &data) {
        if current == 0 {
            write_verified(node, 0).context("cannot undo unrecorded bypass")?;
        }
        return Err(err);
    }
    Ok(())
}

fn write_thermal(node: &Path, value: i32) -> Result<()> {
    // Vendor HAL owns this node; relabel + unlock around the write so it
    // cannot immediately undo the value (pre-hardening behaviour).
    run_helper(
        "/system/bin/chcon",
        &[std::ffi::OsStr::new(THERMAL_CONTEXT), node.as_os_str()],
    );
    write_verified_mode(node, value, true)
}

pub(super) fn set_global(node: &Path, index: i32) -> Result<()> {
    let _lock = config::lock("tuning.thermal.lock")?;
    ensure!(
        index >= 0 && profile_name(index).is_some(),
        "invalid profile {index}"
    );
    write_thermal(node, index)?;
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

/// Outcome of one thermal reconciliation pass.
#[derive(Debug, PartialEq)]
pub(super) enum ThermalOutcome {
    /// Node now holds the desired profile (or baseline restored).
    Applied,
    /// A saved override existed but the node no longer held the applied
    /// value (vendor HAL rewrote it). Owner was forgotten; the caller
    /// should retry so the override is re-established from the new
    /// baseline instead of reporting success and never retrying.
    Drifted,
}

// Hold the original baseline across A -> B, but never restore over a vendor change.
pub(super) fn thermal(config: &Config, target: Option<i32>) -> Result<ThermalOutcome> {
    let _lock = config::lock("tuning.thermal.lock")?;
    let node = thermal_node(config).context("thermal node unavailable")?;
    let current = read_i32(&node).context("cannot read thermal profile")?;
    let baseline = match saved_override(&node) {
        Some((_, applied)) if current != applied => {
            forget(THERMAL_OWNER)?;
            return Ok(ThermalOutcome::Drifted);
        }
        Some((original, _)) => original,
        None if target.is_none() => return forget(THERMAL_OWNER).map(|_| ThermalOutcome::Applied),
        None => current,
    };
    let next = target.unwrap_or(baseline);
    if next == baseline {
        write_thermal(&node, baseline)?;
        return forget(THERMAL_OWNER).map(|_| ThermalOutcome::Applied);
    }
    if next == current {
        return Ok(ThermalOutcome::Applied);
    }
    ensure!(baseline >= 0, "invalid thermal baseline {baseline}");
    let data = format!("{}\n{}\n{baseline}:{next}", boot_id()?, node.display());
    write_thermal(&node, next)?;
    if let Err(err) = config::replace(&config_path().with_file_name(THERMAL_OWNER), &data) {
        write_thermal(&node, current).context("cannot undo unrecorded thermal override")?;
        return Err(err);
    }
    info!("per-app thermal profile {next} applied");
    Ok(ThermalOutcome::Applied)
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
