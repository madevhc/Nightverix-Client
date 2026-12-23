use std::fs;
use std::path::PathBuf;

pub fn app_data_dir() -> PathBuf {
    if let Some(path) = std::env::var_os("NIGHTVERIX_DATA_DIR") {
        let dir = PathBuf::from(path);
        if dir.is_absolute() {
            let _ = fs::create_dir_all(&dir);
            return dir;
        }
    }
    let base = dirs::data_dir().unwrap_or_else(std::env::temp_dir);
    let dir = base.join("nightverix-client");
    let _ = fs::create_dir_all(&dir);
    dir
}

pub fn instances_dir() -> PathBuf {
    let dir = app_data_dir().join("instances");
    let _ = fs::create_dir_all(&dir);
    dir
}

pub fn cache_dir() -> PathBuf {
    let dir = app_data_dir().join("cache");
    let _ = fs::create_dir_all(&dir);
    dir
}

pub fn read_json<T: serde::de::DeserializeOwned>(path: &PathBuf) -> Option<T> {
    let content = fs::read_to_string(path).ok()?;
    serde_json::from_str(&content).ok()
}

pub fn write_json<T: serde::Serialize>(path: &PathBuf, value: &T) -> std::io::Result<()> {
    let content = serde_json::to_string_pretty(value)?;
    fs::write(path, content)
}

#[cfg(test)]
pub mod test_support {
    use std::ffi::OsString;
    use std::path::Path;
    use std::sync::{Mutex, MutexGuard, PoisonError};

    const DATA_DIR_VARIABLE: &str = "NIGHTVERIX_DATA_DIR";
    static ENVIRONMENT: Mutex<()> = Mutex::new(());

    pub struct DataRoot {
        previous: Option<OsString>,
        _exclusive: MutexGuard<'static, ()>,
    }

    impl DataRoot {
        pub fn new(path: &Path) -> Self {
            let exclusive = ENVIRONMENT.lock().unwrap_or_else(PoisonError::into_inner);
            let previous = std::env::var_os(DATA_DIR_VARIABLE);
            std::env::set_var(DATA_DIR_VARIABLE, path);
            Self {
                previous,
                _exclusive: exclusive,
            }
        }
    }

    impl Drop for DataRoot {
        fn drop(&mut self) {
            match &self.previous {
                Some(value) => std::env::set_var(DATA_DIR_VARIABLE, value),
                None => std::env::remove_var(DATA_DIR_VARIABLE),
            }
        }
    }
}
