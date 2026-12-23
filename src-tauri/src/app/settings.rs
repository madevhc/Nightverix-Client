use serde::{Deserialize, Serialize};
use std::path::Path;
use std::path::PathBuf;

use crate::account::session_store;
use crate::app::storage;

fn settings_path() -> PathBuf {
    storage::app_data_dir().join("settings.json")
}

fn default_ram_min() -> u64 {
    1024
}
fn default_jvm_preset() -> String {
    "none".to_string()
}
fn default_empty() -> String {
    String::new()
}

#[derive(Serialize, Deserialize, Clone)]
#[serde(rename_all = "camelCase")]
pub struct PerformanceSettings {
    pub profile: String,
    pub ram_mb: u64,
    #[serde(default = "default_ram_min")]
    pub ram_min_mb: u64,
    pub cpu_percent: u32,
    #[serde(default = "default_jvm_preset")]
    pub jvm_preset: String,
    #[serde(default = "default_empty")]
    pub custom_jvm_args: String,
    #[serde(default = "default_empty")]
    pub custom_java_path: String,
}

impl Default for PerformanceSettings {
    fn default() -> Self {
        Self {
            profile: "custom".to_string(),
            ram_mb: 4096,
            ram_min_mb: 1024,
            cpu_percent: 100,
            jvm_preset: "none".to_string(),
            custom_jvm_args: String::new(),
            custom_java_path: String::new(),
        }
    }
}

pub fn load() -> PerformanceSettings {
    storage::read_json(&settings_path()).unwrap_or_default()
}

#[tauri::command]
pub fn get_performance_settings() -> PerformanceSettings {
    load()
}

#[tauri::command]
pub fn set_performance_settings(
    profile: String,
    ram_mb: u64,
    cpu_percent: u32,
    ram_min_mb: Option<u64>,
    jvm_preset: Option<String>,
    custom_jvm_args: Option<String>,
    custom_java_path: Option<String>,
) -> Result<(), String> {
    let mut settings = load();
    settings.profile = profile;
    settings.ram_mb = ram_mb;
    settings.cpu_percent = cpu_percent.clamp(1, 100);
    if let Some(min) = ram_min_mb {
        settings.ram_min_mb = min;
    }
    if let Some(preset) = jvm_preset {
        settings.jvm_preset = preset;
    }
    if let Some(args) = custom_jvm_args {
        settings.custom_jvm_args = args;
    }
    if let Some(java) = custom_java_path {
        settings.custom_java_path = java;
    }
    storage::write_json(&settings_path(), &settings).map_err(|e| e.to_string())
}

fn app_settings_path() -> PathBuf {
    storage::app_data_dir().join("app_settings.json")
}

fn default_width() -> u32 {
    1024
}
fn default_height() -> u32 {
    768
}
fn default_launcher_behavior() -> String {
    "keep_open".to_string()
}
fn default_concurrent_downloads() -> u32 {
    6
}
fn default_true() -> bool {
    true
}
fn default_false() -> bool {
    false
}
fn default_log_level() -> String {
    "info".to_string()
}

#[derive(Serialize, Deserialize, Clone)]
#[serde(rename_all = "camelCase")]
pub struct GameWindowSettings {
    #[serde(default = "default_width")]
    pub width: u32,
    #[serde(default = "default_height")]
    pub height: u32,
    #[serde(default = "default_false")]
    pub fullscreen: bool,
    #[serde(default = "default_launcher_behavior")]
    pub launcher_behavior: String,
}

impl Default for GameWindowSettings {
    fn default() -> Self {
        Self {
            width: 1024,
            height: 768,
            fullscreen: false,
            launcher_behavior: "keep_open".to_string(),
        }
    }
}

#[derive(Serialize, Deserialize, Clone)]
#[serde(rename_all = "camelCase")]
pub struct LauncherAppSettings {
    #[serde(default)]
    pub window: GameWindowSettings,
    #[serde(default = "default_concurrent_downloads")]
    pub concurrent_downloads: u32,
    #[serde(default = "default_false")]
    pub streamer_mode: bool,
    #[serde(default = "default_true")]
    pub remember_session: bool,
    #[serde(default = "default_true")]
    pub discord_show_server: bool,
    #[serde(default = "default_true")]
    pub discord_show_time: bool,
    #[serde(default = "default_true")]
    pub notify_on_download: bool,
    #[serde(default = "default_true")]
    pub notify_on_game_ready: bool,
    #[serde(default = "default_true")]
    pub auto_open_console_on_crash: bool,
    #[serde(default = "default_log_level")]
    pub log_level: String,
}

impl Default for LauncherAppSettings {
    fn default() -> Self {
        Self {
            window: GameWindowSettings::default(),
            concurrent_downloads: 6,
            streamer_mode: false,
            remember_session: true,
            discord_show_server: true,
            discord_show_time: true,
            notify_on_download: true,
            notify_on_game_ready: true,
            auto_open_console_on_crash: true,
            log_level: "info".to_string(),
        }
    }
}

pub fn load_app_settings() -> LauncherAppSettings {
    storage::read_json(&app_settings_path()).unwrap_or_default()
}

#[tauri::command]
pub fn get_app_settings() -> LauncherAppSettings {
    load_app_settings()
}

#[tauri::command]
pub fn set_app_settings(settings: LauncherAppSettings) -> Result<(), String> {
    let previous = load_app_settings();
    if previous.remember_session && !settings.remember_session {
        session_store::clear()?;
    }
    storage::write_json(&app_settings_path(), &settings).map_err(|e| e.to_string())?;
    if !previous.remember_session && settings.remember_session {
        session_store::persist_session()?;
    }
    crate::app::discord::refresh_activity();
    Ok(())
}

#[tauri::command]
pub fn get_data_directory() -> String {
    storage::app_data_dir().to_string_lossy().to_string()
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
pub struct StorageInstanceUsage {
    pub id: String,
    pub name: String,
    pub bytes: u64,
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
pub struct StorageUsage {
    pub total_bytes: u64,
    pub instances: Vec<StorageInstanceUsage>,
    pub shared_game_bytes: u64,
    pub cache_bytes: u64,
    pub skins_bytes: u64,
    pub launcher_data_bytes: u64,
}

fn directory_size(path: &Path) -> u64 {
    let Ok(entries) = std::fs::read_dir(path) else {
        return 0;
    };
    entries
        .flatten()
        .map(|entry| {
            let path = entry.path();
            let Ok(metadata) = std::fs::symlink_metadata(&path) else {
                return 0;
            };
            if metadata.file_type().is_symlink() {
                0
            } else if metadata.is_file() {
                metadata.len()
            } else if metadata.is_dir() {
                directory_size(&path)
            } else {
                0
            }
        })
        .sum()
}

#[tauri::command]
pub async fn get_storage_usage() -> Result<StorageUsage, String> {
    tokio::task::spawn_blocking(|| {
        let root = storage::app_data_dir();
        let instance_defs = crate::game::instances::list_instances();
        let instances = instance_defs
            .into_iter()
            .map(|instance| StorageInstanceUsage {
                bytes: directory_size(&storage::instances_dir().join(&instance.id)),
                id: instance.id,
                name: instance.name,
            })
            .collect::<Vec<_>>();

        let shared_game_bytes = directory_size(&crate::game::paths::versions_dir())
            + directory_size(&crate::game::paths::libraries_dir())
            + directory_size(&crate::game::paths::assets_dir())
            + directory_size(&root.join("natives"));
        let cache_bytes = directory_size(&storage::cache_dir());
        let skins_bytes = directory_size(&root.join("skin_library"));
        let launcher_data_bytes = std::fs::read_dir(&root)
            .ok()
            .into_iter()
            .flatten()
            .flatten()
            .filter_map(|entry| entry.metadata().ok())
            .filter(|metadata| metadata.is_file())
            .map(|metadata| metadata.len())
            .sum::<u64>();
        let instances_bytes = instances.iter().map(|instance| instance.bytes).sum::<u64>();
        Ok(StorageUsage {
            total_bytes: instances_bytes
                + shared_game_bytes
                + cache_bytes
                + skins_bytes
                + launcher_data_bytes,
            instances,
            shared_game_bytes,
            cache_bytes,
            skins_bytes,
            launcher_data_bytes,
        })
    })
    .await
    .map_err(|error| format!("No se pudo calcular el almacenamiento: {error}"))?
}

#[tauri::command]
pub fn open_data_directory(app: tauri::AppHandle) -> Result<(), String> {
    use tauri_plugin_opener::OpenerExt;
    let path = storage::app_data_dir().to_string_lossy().to_string();
    app.opener()
        .open_path(&path, None::<&str>)
        .map_err(|e| format!("No se pudo abrir la carpeta: {e}"))
}

fn directory_entries(path: &Path) -> impl Iterator<Item = std::fs::DirEntry> {
    std::fs::read_dir(path).into_iter().flatten().flatten()
}

#[tauri::command]
pub fn clean_cache_directory() -> Result<u64, String> {
    let mut freed_bytes = 0;
    for entry in directory_entries(&storage::cache_dir()) {
        let Ok(metadata) = entry.metadata() else {
            continue;
        };
        if metadata.is_dir() {
            let _ = std::fs::remove_dir_all(entry.path());
        } else if metadata.is_file() && std::fs::remove_file(entry.path()).is_ok() {
            freed_bytes += metadata.len();
        }
    }

    let temp_dir = storage::app_data_dir().join("temp");
    if temp_dir.exists() {
        let _ = std::fs::remove_dir_all(&temp_dir);
        let _ = std::fs::create_dir_all(&temp_dir);
    }
    Ok(freed_bytes)
}

#[tauri::command]
pub fn clean_logs_directory() -> Result<u32, String> {
    let deleted_files = directory_entries(&storage::instances_dir())
        .map(|instance| instance.path().join("logs"))
        .flat_map(|logs_dir| directory_entries(&logs_dir))
        .map(|entry| entry.path())
        .filter(|path| is_log_file(path) && std::fs::remove_file(path).is_ok())
        .count();
    Ok(deleted_files as u32)
}

fn is_log_file(path: &Path) -> bool {
    matches!(
        path.extension().and_then(|extension| extension.to_str()),
        Some("gz" | "log")
    )
}

fn offline_profile_path() -> PathBuf {
    storage::app_data_dir().join("offline-profile.json")
}

fn validate_offline_username(username: &str) -> Result<String, String> {
    let username = username.trim();
    if !(3..=16).contains(&username.len())
        || !username
            .bytes()
            .all(|c| c.is_ascii_alphanumeric() || c == b'_')
    {
        return Err("Usa entre 3 y 16 caracteres: letras A-Z, números o guion bajo (_).".into());
    }
    Ok(username.to_owned())
}

#[tauri::command]
pub fn get_offline_username() -> Result<String, String> {
    let path = offline_profile_path();
    match std::fs::read_to_string(&path) {
        Ok(content) => {
            let username: String = serde_json::from_str(&content)
                .map_err(|e| format!("No se pudo leer el perfil local: {e}"))?;
            validate_offline_username(&username)
        }
        Err(e) if e.kind() == std::io::ErrorKind::NotFound => Ok("Jugador".into()),
        Err(e) => Err(format!("No se pudo leer el perfil local: {e}")),
    }
}

#[tauri::command]
pub fn set_offline_username(username: String) -> Result<String, String> {
    let username = validate_offline_username(&username)?;
    storage::write_json(&offline_profile_path(), &username)
        .map_err(|e| format!("No se pudo guardar el perfil local: {e}"))?;
    Ok(username)
}
#[cfg(test)]
mod offline_profile_tests {
    use super::validate_offline_username;

    #[test]
    fn accepts_and_trims_valid_names() {
        assert_eq!(
            validate_offline_username("  MA_Dev123  ").unwrap(),
            "MA_Dev123"
        );
        assert!(validate_offline_username("abc").is_ok());
        assert!(validate_offline_username("Abcdefghijklm_12").is_ok());
    }

    #[test]
    fn rejects_invalid_names() {
        for name in [
            "",
            "ab",
            "abcdefghijklmnopq",
            "Dos Nombres",
            "José",
            "../abc",
            "abc\nxyz",
        ] {
            assert!(validate_offline_username(name).is_err(), "{name:?}");
        }
    }
}
