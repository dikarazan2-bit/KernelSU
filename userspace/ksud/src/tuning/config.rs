use super::*;
use std::io::{ErrorKind, Write};

pub(super) type Config = HashMap<String, String>;

// Never lock tuning.conf itself: persist() replaces its inode.
pub(super) fn lock(name: &str) -> Result<fs::File> {
    let path = config_path().with_file_name(name);
    fs::create_dir_all(path.parent().context("missing tuning directory")?)?;
    let file = fs::OpenOptions::new()
        .write(true)
        .create(true)
        .truncate(false)
        .mode(0o600)
        .custom_flags(libc::O_NOFOLLOW)
        .open(&path)?;
    file.lock()
        .with_context(|| format!("lock {}", path.display()))?;
    Ok(file)
}

pub(super) fn replace(path: &Path, data: &str) -> Result<()> {
    let dir = path.parent().context("missing tuning directory")?;
    let mut tmp = tempfile::NamedTempFile::new_in(dir)?;
    tmp.write_all(data.as_bytes())?;
    tmp.as_file().sync_all()?;
    tmp.persist(path)
        .with_context(|| format!("save {}", path.display()))?;
    Ok(())
}

fn read(path: &Path) -> Result<Config> {
    let content = match fs::read_to_string(path) {
        Ok(data) => data,
        Err(err) if err.kind() == ErrorKind::NotFound => return Ok(Config::new()),
        Err(err) => return Err(err.into()),
    };
    Ok(content
        .lines()
        .map(str::trim)
        .filter(|line| !line.starts_with('#'))
        .filter_map(|line| line.split_once('='))
        .map(|(k, v)| (k.trim().to_owned(), v.trim().to_owned()))
        .collect())
}

pub(super) fn load_config() -> Config {
    read(&config_path()).unwrap_or_else(|err| {
        warn!("cannot read tuning config: {err:#}");
        Config::new()
    })
}

pub(super) fn edit_config(edit: impl FnOnce(&mut Config)) -> Result<()> {
    let _lock = lock("tuning.config.lock")?;
    let path = config_path();
    let mut config = read(&path)?;
    let previous = config.clone();
    edit(&mut config);
    if config == previous {
        return Ok(());
    }
    let mut lines = Vec::with_capacity(config.len());
    for (key, value) in config {
        if value.contains(['\n', '\r']) {
            bail!("invalid value for {key}");
        }
        lines.push(format!("{key}={value}\n"));
    }
    lines.sort_unstable();
    replace(&path, &lines.concat())
}

pub(super) fn update_config(key: &str, value: &str) -> Result<()> {
    edit_config(|config| {
        config.insert(key.to_owned(), value.to_owned());
    })
}

pub(super) fn remove_config(key: &str) -> Result<()> {
    edit_config(|config| {
        config.remove(key);
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn replace_preserves_old_snapshot_and_private_mode() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("tuning.conf");
        replace(&path, "persist=0\n").unwrap();
        let old = fs::File::open(&path).unwrap();
        replace(&path, "persist=1\nthermal_apps=10000:9\n").unwrap();
        assert_eq!(std::io::read_to_string(old).unwrap(), "persist=0\n");
        assert_eq!(read(&path).unwrap()["thermal_apps"], "10000:9");
        assert_eq!(fs::metadata(path).unwrap().permissions().mode() & 0o077, 0);
    }
}
