use std::path::PathBuf;

use crate::app::storage;

pub fn versions_dir() -> PathBuf {
    let dir = storage::app_data_dir().join("versions");
    let _ = std::fs::create_dir_all(&dir);
    dir
}

pub fn libraries_dir() -> PathBuf {
    let dir = storage::app_data_dir().join("libraries");
    let _ = std::fs::create_dir_all(&dir);
    dir
}

pub fn assets_dir() -> PathBuf {
    let dir = storage::app_data_dir().join("assets");
    let _ = std::fs::create_dir_all(&dir);
    dir
}

pub fn natives_dir(version_id: &str) -> PathBuf {
    let dir = storage::app_data_dir().join("natives").join(version_id);
    let _ = std::fs::create_dir_all(&dir);
    dir
}
