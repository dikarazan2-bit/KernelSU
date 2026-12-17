//! Reconfigure only active swap: an inactive zram0 may contain a filesystem.

use super::*;
use anyhow::ensure;
use std::os::unix::fs::FileTypeExt;

const SIZE_KEY: &str = "zram_size_gb";
const ALGORITHM_KEY: &str = "zram_algorithm";
const SWAPOFF: &str = "/system/bin/swapoff";
const MKSWAP: &str = "/system/bin/mkswap";
const SWAPON: &str = "/system/bin/swapon";

// Hold this across both the device operation and persistence. Never acquire it
// while holding the config lock: swapoff can take a long time.
fn lock() -> Result<fs::File> {
    config::lock("tuning.zram.lock")
}

pub fn set_zram_size(size_gb: u64) -> Result<()> {
    let _lock = lock()?;
    if size_gb == 0 {
        // Auto leaves the running device alone until init configures it next boot.
        remove_config(SIZE_KEY)?;
    } else {
        apply(Some(size_gb), None)?;
        update_config(SIZE_KEY, &size_gb.to_string()).context("zram size applied but not saved")?;
    }
    println!("ok");
    Ok(())
}

pub fn set_zram_algorithm(algorithm: &str) -> Result<()> {
    let _lock = lock()?;
    apply(None, Some(algorithm))?;
    update_config(ALGORITHM_KEY, algorithm).context("zram algorithm applied but not saved")?;
    println!("ok");
    Ok(())
}

pub(super) fn restore(config: &HashMap<String, String>) -> Result<()> {
    if !config.contains_key(SIZE_KEY) && !config.contains_key(ALGORITHM_KEY) {
        return Ok(());
    }
    let _lock = lock()?;
    // A setter may have completed since apply_persisted took its snapshot.
    let current = load_config();
    if [SIZE_KEY, ALGORITHM_KEY, "persist"]
        .iter()
        .any(|key| current.get(*key) != config.get(*key))
    {
        bail!("tuning config changed; skipping stale zram restore");
    }
    let size = config
        .get(SIZE_KEY)
        .map(|s| s.parse::<u64>())
        .transpose()
        .context("invalid saved zram size")?
        .filter(|&gb| gb != 0);
    apply(size, config.get(ALGORITHM_KEY).map(String::as_str))
}

#[derive(Debug, PartialEq)]
struct Settings<'a> {
    bytes: u64,
    algorithm: &'a str,
}

fn settings<'a>(
    bytes: u64,
    available: &'a str,
    size_gb: Option<u64>,
    algorithm: Option<&'a str>,
) -> Result<(Settings<'a>, Settings<'a>)> {
    let mut selected = available
        .split_whitespace()
        .filter_map(|s| s.strip_prefix('[')?.strip_suffix(']'));
    let active = selected.next().context("missing active zram algorithm")?;
    ensure!(
        !active.is_empty() && selected.next().is_none(),
        "invalid active zram algorithm"
    );
    let algorithm = algorithm.unwrap_or(active);
    ensure!(
        !algorithm.contains(['[', ']'])
            && (algorithm == active || available.split_whitespace().any(|s| s == algorithm)),
        "unsupported zram algorithm {algorithm:?}"
    );
    let target = match size_gb {
        Some(gb) => {
            ensure!(
                ZRAM_SIZE_OPTIONS_GB.contains(&gb),
                "unsupported zram size {gb}GB"
            );
            gb.checked_mul(1 << 30).context("zram size overflow")?
        }
        None => bytes,
    };
    Ok((
        Settings {
            bytes,
            algorithm: active,
        },
        Settings {
            bytes: target,
            algorithm,
        },
    ))
}

#[derive(Debug, PartialEq)]
struct Swap {
    used_kib: u64,
    priority: i32,
}

fn parse_swaps(text: &str) -> Result<Option<Swap>> {
    let mut lines = text.lines();
    ensure!(
        lines.next().is_some_and(|s| s
            .split_whitespace()
            .eq(["Filename", "Type", "Size", "Used", "Priority"])),
        "invalid /proc/swaps header"
    );
    for line in lines {
        let mut fields = line.split_whitespace();
        if !matches!(fields.next(), Some(ZRAM_DEV | "/dev/zram0")) {
            continue;
        }
        ensure!(
            fields.next() == Some("partition"),
            "unexpected zram swap type"
        );
        let size: u64 = fields.next().context("missing swap size")?.parse()?;
        let used_kib = fields.next().context("missing swap usage")?.parse()?;
        let priority = fields.next().context("missing swap priority")?.parse()?;
        ensure!(
            size > 0 && used_kib <= size && priority <= 32767,
            "invalid zram swap state"
        );
        return Ok(Some(Swap { used_kib, priority }));
    }
    Ok(None)
}

pub(super) fn active() -> bool {
    swap().is_ok_and(|state| state.is_some())
}

fn swap() -> Result<Option<Swap>> {
    parse_swaps(&fs::read_to_string("/proc/swaps").context("read /proc/swaps")?)
}

fn node(name: &str) -> PathBuf {
    Path::new(ZRAM_SYSFS).join(name)
}

fn preflight(swap: &Swap) -> Result<()> {
    ensure!(
        fs::metadata(ZRAM_DEV)?.file_type().is_block_device(),
        "{ZRAM_DEV} is not a block device"
    );
    for tool in [SWAPOFF, MKSWAP, SWAPON] {
        let meta = fs::metadata(tool).with_context(|| format!("missing {tool}"))?;
        ensure!(
            meta.is_file() && meta.permissions().mode() & 0o111 != 0,
            "not executable: {tool}"
        );
    }
    for name in ["reset", "comp_algorithm", "disksize"] {
        fs::OpenOptions::new()
            .write(true)
            .open(node(name))
            .with_context(|| format!("cannot write zram {name}"))?;
    }
    // Reset detaches a writeback device and clears the memory limit.
    if node("backing_dev").try_exists()? {
        ensure!(
            fs::read_to_string(node("backing_dev"))?.trim() == "none",
            "zram writeback is configured"
        );
    }
    if node("mm_stat").try_exists()? {
        let stats = fs::read_to_string(node("mm_stat"))?;
        ensure!(
            stats.split_whitespace().nth(3) == Some("0"),
            "cannot safely reset zram memory limit"
        );
    }
    if swap.used_kib != 0 {
        let meminfo = fs::read_to_string("/proc/meminfo")?;
        let available = meminfo
            .lines()
            .find_map(|line| line.strip_prefix("MemAvailable:"))
            .and_then(|value| value.split_whitespace().next())
            .context("missing MemAvailable")?
            .parse::<u64>()?;
        // Conservative estimate, not a reservation: swapoff must still succeed.
        ensure!(
            available.saturating_sub(64 * 1024) >= swap.used_kib,
            "insufficient available memory for zram swapoff"
        );
    }
    Ok(())
}

fn run(tool: &str, args: &[&str]) -> Result<()> {
    let output = Command::new(tool)
        .args(args)
        .arg(ZRAM_DEV)
        .output()
        .with_context(|| format!("execute {tool}"))?;
    ensure!(
        output.status.success(),
        "{tool} exited with {}: {}",
        output.status,
        String::from_utf8_lossy(&output.stderr).trim()
    );
    Ok(())
}

fn activate(priority: i32) -> Result<()> {
    // Negative priorities are kernel-assigned. Some Android swapon builds
    // lack -p; prefer working swap over leaving it offline in that case.
    if priority >= 0 {
        match run(SWAPON, &["-p", &priority.to_string()]) {
            Ok(()) => return verify_active(),
            Err(err) => {
                if swap()?.is_some() {
                    return Err(err);
                }
                warn!("cannot restore zram priority {priority}: {err:#}; trying default");
            }
        }
    }
    run(SWAPON, &[])?;
    verify_active()
}

fn verify_active() -> Result<()> {
    ensure!(swap()?.is_some(), "swapon succeeded but zram is inactive");
    Ok(())
}

fn reset() -> Result<()> {
    ensure!(swap()?.is_none(), "zram swap is still active");
    fs::write(node("reset"), "1").context("reset zram")
}

fn configure(target: &Settings<'_>, priority: i32) -> Result<()> {
    fs::write(node("comp_algorithm"), target.algorithm).context("set zram algorithm")?;
    fs::write(node("disksize"), target.bytes.to_string()).context("set zram size")?;
    let available = fs::read_to_string(node("comp_algorithm"))?;
    let bytes = fs::read_to_string(node("disksize"))?.trim().parse()?;
    let (actual, _) = settings(bytes, &available, None, None)?;
    ensure!(&actual == target, "unexpected zram settings: {actual:?}");
    run(MKSWAP, &[])?;
    activate(priority)
}

fn apply(size_gb: Option<u64>, algorithm: Option<&str>) -> Result<()> {
    if size_gb.is_none() && algorithm.is_none() {
        return Ok(());
    }
    let available = fs::read_to_string(node("comp_algorithm")).context("read zram algorithms")?;
    let bytes = fs::read_to_string(node("disksize"))
        .context("read zram size")?
        .trim()
        .parse()?;
    let (old, target) = settings(bytes, &available, size_gb, algorithm)?;
    if old == target {
        return Ok(());
    }
    let active = swap()?.context("refusing to reset inactive zram")?;
    ensure!(old.bytes != 0, "active zram reports zero size");
    preflight(&active)?;
    run(SWAPOFF, &[])?;

    // Until reset succeeds the original swap header is still usable. After
    // reset we must rebuild it, but never reset a device reactivated elsewhere.
    if let Err(err) = reset() {
        if let Err(recovery) = activate(active.priority) {
            return Err(err.context(format!("original swap reactivation failed: {recovery:#}")));
        }
        return Err(err.context("original swap reactivated"));
    }
    if let Err(err) = configure(&target, active.priority) {
        let rollback = reset().and_then(|()| configure(&old, active.priority));
        return match rollback {
            Ok(()) => Err(err.context("original zram settings restored")),
            Err(recovery) => Err(err.context(format!("zram rollback failed: {recovery:#}"))),
        };
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn combined_restore_and_noop() {
        let (old, target) = settings(1 << 31, "[lz4] zstd", Some(4), Some("zstd")).unwrap();
        assert_eq!(old.algorithm, "lz4");
        assert_eq!(target.algorithm, "zstd");
        assert_eq!(target.bytes, 4 << 30);
        let (old, target) = settings(1 << 31, "[lz4] zstd", Some(2), Some("lz4")).unwrap();
        assert_eq!(old, target);
    }

    #[test]
    fn reject_invalid_targets_and_ambiguous_state() {
        assert!(settings(1, "[lz4] zstd", Some(u64::MAX), None).is_err());
        assert!(settings(1, "[lz4] zstd", None, Some("zstd\n")).is_err());
        assert!(settings(1, "lz4 zstd", None, Some("lz4")).is_err());
        assert!(settings(1, "[lz4] [zstd]", None, None).is_err());
    }

    #[test]
    fn swap_identity_and_priority() {
        let header = "Filename Type Size Used Priority\n";
        let other = format!("{header}/dev/block/zram01 partition 100 0 -2\n");
        assert_eq!(parse_swaps(&other).unwrap(), None);
        for dev in [ZRAM_DEV, "/dev/zram0"] {
            let text = format!("{other}{dev} partition 100 42 0\n");
            assert_eq!(
                parse_swaps(&text).unwrap(),
                Some(Swap {
                    used_kib: 42,
                    priority: 0
                })
            );
        }
        assert!(parse_swaps(&format!("{header}{ZRAM_DEV} partition 100 0")).is_err());
        assert!(parse_swaps("").is_err());
    }
}
