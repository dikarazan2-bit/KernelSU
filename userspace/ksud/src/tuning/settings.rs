use super::*;
use anyhow::ensure;

pub(super) fn parse_uclamp(raw: &str) -> Option<i32> {
    if raw == "max" {
        return Some(100);
    }
    let value = raw.parse::<f32>().ok()?;
    (0.0..=100.0).contains(&value).then_some(value as i32)
}

pub(super) fn uclamp(name: &str, file: &str) -> Option<i32> {
    parse_uclamp(&read_node(&cgroup_path(name, file))?)
}

pub(super) fn mglru(raw: &str) -> Option<bool> {
    let mask = match raw.strip_prefix("0x") {
        Some(hex) => u32::from_str_radix(hex, 16).ok()?,
        None => raw.parse::<u32>().ok()?,
    };
    Some(mask & 1 != 0)
}

pub(super) fn network(path: &str, value: &str) -> Result<()> {
    ensure!(
        !value.is_empty()
            && value
                .bytes()
                .all(|c| c.is_ascii_alphanumeric() || b"_-.".contains(&c)),
        "invalid network setting"
    );
    if path == TCP_CURRENT {
        let available = fs::read_to_string(TCP_AVAILABLE)?;
        ensure!(
            available.split_whitespace().any(|v| v == value),
            "TCP algorithm {value} unavailable"
        );
    }
    let node = Path::new(path);
    if read_node(node).as_deref() != Some(value) {
        fs::write(node, value).with_context(|| format!("write {path}"))?;
        ensure!(
            read_node(node).as_deref() == Some(value),
            "{path} did not accept {value}"
        );
    }
    Ok(())
}

pub(super) fn cgroup(name: &str, key: &str, value: i32) -> Result<()> {
    ensure!(CGROUP_NAMES.contains(&name), "unknown cgroup {name}");
    let file = match key {
        "uclamp_min" if (0..=100).contains(&value) => {
            ensure!(
                uclamp(name, "cpu.uclamp.max").is_none_or(|max| value <= max),
                "minimum exceeds maximum"
            );
            "cpu.uclamp.min"
        }
        "uclamp_max" if (0..=100).contains(&value) => {
            ensure!(
                uclamp(name, "cpu.uclamp.min").is_none_or(|min| value >= min),
                "maximum below minimum"
            );
            "cpu.uclamp.max"
        }
        "shares" if (1024..=20480).contains(&value) => "cpu.shares",
        _ => bail!("invalid cgroup setting {key}={value}"),
    };
    let path = cgroup_path(name, file);
    fs::write(&path, value.to_string()).with_context(|| format!("write {}", path.display()))?;
    Ok(())
}

fn number(raw: &str, min: i32, max: i32) -> Result<i32> {
    let value = raw.parse::<i32>()?;
    ensure!(
        (min..=max).contains(&value),
        "{value} outside {min}..={max}"
    );
    Ok(value)
}

// Keep restoring independent controls after a missing or rejected vendor node.
struct Restore<'a> {
    config: &'a Config,
    ok: usize,
    failed: usize,
}

impl Restore<'_> {
    fn apply(&mut self, key: &str, apply: impl FnOnce(&str) -> Result<()>) {
        let Some(raw) = self.config.get(key) else {
            return;
        };
        match apply(raw) {
            Ok(()) => self.ok += 1,
            Err(err) => {
                self.failed += 1;
                warn!("restore {key}={raw}: {err:#}");
            }
        }
    }
}

pub(super) fn restore(config: &Config) -> Result<()> {
    let mut saved = Restore {
        config,
        ok: 0,
        failed: 0,
    };
    saved.apply("thermal_profile", |raw| {
        let index = raw.parse()?;
        let node = wait_for_node(
            THERMAL_NODES,
            config.get("thermal_node").map(String::as_str),
            20,
        )
        .context("thermal node unavailable")?;
        controls::set_global(&node, index)
    });
    // Unlock only when explicitly requested. Apply a requested lock last, even on failure.
    let lock_current = config.get("charge_writable").is_some_and(|raw| raw == "0");
    if !lock_current {
        saved.apply("charge_writable", |raw| {
            controls::writable(number(raw, 0, 1)? == 1)
        });
    }
    saved.apply("charge_current_ua", |raw| {
        controls::charge_current(raw.parse()?)
    });
    if lock_current {
        saved.apply("charge_writable", |_| controls::writable(false));
    }
    saved.apply("bypass_charging", |raw| {
        if number(raw, 0, 1)? == 0 {
            return Ok(());
        }
        let node = wait_for_node(
            BYPASS_NODES,
            config.get("bypass_node").map(String::as_str),
            20,
        )
        .context("bypass node unavailable")?;
        controls::bypass(&node, true)
    });
    for (key, path, min, max) in [
        ("sched_skip_headroom", SCHED_SKIP_HEADROOM, 0, 1),
        ("sched_pelt_multiplier", SCHED_PELT_MULTIPLIER, 0, 1),
        ("sched_hr_scaling", SCHED_HR_SCALING, 0, 1),
        ("sched_boost_hr_lp", SCHED_BOOST_HR_LP, -50, 100),
        ("sched_boost_hr_big", SCHED_BOOST_HR_BIG, -50, 100),
        ("sched_boost_hr_prime", SCHED_BOOST_HR_PRIME, -50, 30),
        ("vm_swappiness", SWAPPINESS, 0, 100),
        ("vm_vfs_cache", VFS_CACHE_PRESSURE, 0, 1000),
        ("vm_kcompressd", KCOMPRESSD, 0, i32::MAX),
        ("vm_mglru_ttl", MGLRU_MIN_TTL, 0, 10000),
    ] {
        saved.apply(key, |raw| write_i32_str(path, number(raw, min, max)?));
    }
    saved.apply("vm_mglru", |raw| set_mglru_state(number(raw, 0, 1)? == 1));
    saved.apply("tcp_congestion_control", |raw| network(TCP_CURRENT, raw));
    saved.apply("default_qdisc", |raw| network(QDISC_CURRENT, raw));
    for name in CGROUP_NAMES {
        // Widen the existing interval before moving it past the current maximum.
        let min = config
            .get(&format!("cgroup_{name}_uclamp_min"))
            .and_then(|v| v.parse::<i32>().ok());
        let keys = if min
            .zip(uclamp(name, "cpu.uclamp.max"))
            .is_some_and(|(a, b)| a > b)
        {
            ["uclamp_max", "uclamp_min", "shares"]
        } else {
            ["uclamp_min", "uclamp_max", "shares"]
        };
        for key in keys {
            saved.apply(&format!("cgroup_{name}_{key}"), |raw| {
                cgroup(name, key, raw.parse()?)
            });
        }
    }
    // Do not delay charger or thermal monitoring behind a potentially long swapoff.
    let watcher = ensure_tuning_watch_running();
    let zram_key = if config.contains_key("zram_size_gb") {
        "zram_size_gb"
    } else {
        "zram_algorithm"
    };
    saved.apply(zram_key, |_| zram::restore(config));
    info!(
        "kTune restore: {} succeeded, {} failed",
        saved.ok, saved.failed
    );
    watcher?;
    ensure!(
        saved.failed == 0,
        "{} tuning settings failed to restore",
        saved.failed
    );
    Ok(())
}

pub(super) fn set_mglru_state(enabled: bool) -> Result<()> {
    let node = Path::new(MGLRU_ENABLED);
    let current = || read_node(node).and_then(|raw| mglru(&raw));
    if current() != Some(enabled) {
        fs::write(node, if enabled { "y" } else { "n" })?;
        ensure!(current() == Some(enabled), "MGLRU state did not change");
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parse_vendor_values() {
        assert_eq!(parse_uclamp("20.00"), Some(20));
        assert_eq!(parse_uclamp("max"), Some(100));
        assert_eq!(parse_uclamp("NaN"), None);
        assert_eq!(mglru("0"), Some(false));
        assert_eq!(mglru("0x0006"), Some(false));
        assert_eq!(mglru("0x0007"), Some(true));
        assert_eq!(mglru("bad"), None);
        assert!(number("bogus", -50, 100).is_err());
        assert!(number("31", -50, 30).is_err());
    }
}
