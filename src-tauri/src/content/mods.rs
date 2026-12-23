use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::path::PathBuf;
use tauri::AppHandle;

use crate::content::packs;
use crate::game::download::{download_file, Checksum};
use crate::game::instances;

pub fn mods_dir(instance_id: &str) -> std::path::PathBuf {
    let dir = instances::instance_game_dir(instance_id).join("mods");
    let _ = std::fs::create_dir_all(&dir);
    dir
}

fn manifest_path(instance_id: &str) -> PathBuf {
    instances::instance_game_dir(instance_id).join("mods-manifest.json")
}

#[derive(Serialize, Deserialize, Clone)]
#[serde(rename_all = "camelCase")]
struct ManifestEntry {
    project_id: String,
    source: String,
}

#[derive(Serialize, Deserialize, Clone)]
#[serde(untagged)]
enum ManifestEntryRaw {
    Full(ManifestEntry),
    Legacy(String),
}

impl From<ManifestEntryRaw> for ManifestEntry {
    fn from(raw: ManifestEntryRaw) -> Self {
        match raw {
            ManifestEntryRaw::Full(e) => e,
            ManifestEntryRaw::Legacy(project_id) => ManifestEntry {
                project_id,
                source: "modrinth".to_string(),
            },
        }
    }
}

#[derive(Serialize, Deserialize, Default)]
struct ModManifest {
    entries: HashMap<String, ManifestEntryRaw>,
}

fn load_manifest(instance_id: &str) -> ModManifest {
    let path = manifest_path(instance_id);
    let Ok(text) = std::fs::read_to_string(&path) else {
        return ModManifest::default();
    };
    serde_json::from_str(&text).unwrap_or_default()
}

fn save_manifest(instance_id: &str, manifest: &ModManifest) -> Result<(), String> {
    let text = serde_json::to_string_pretty(manifest).map_err(|e| e.to_string())?;
    std::fs::write(manifest_path(instance_id), text).map_err(|e| e.to_string())
}

pub fn record_manifest_entry(
    instance_id: &str,
    filename: &str,
    project_id: &str,
    source: &str,
) -> Result<(), String> {
    let mut manifest = load_manifest(instance_id);
    manifest.entries.insert(
        filename.to_string(),
        ManifestEntryRaw::Full(ManifestEntry {
            project_id: project_id.to_string(),
            source: source.to_string(),
        }),
    );
    save_manifest(instance_id, &manifest)
}

#[derive(Serialize, Clone)]
#[serde(rename_all = "camelCase")]
pub struct InstalledMod {
    pub filename: String,
    pub size_bytes: u64,
    pub project_id: Option<String>,
    pub source: Option<String>,
}

#[tauri::command]
pub fn list_installed_mods(instance_id: String) -> Result<Vec<InstalledMod>, String> {
    instances::get_instance(&instance_id)?;
    let dir = mods_dir(&instance_id);
    let manifest = load_manifest(&instance_id);
    let mut mods = vec![];

    let entries = match std::fs::read_dir(&dir) {
        Ok(e) => e,
        Err(_) => return Ok(vec![]),
    };

    for entry in entries {
        let entry = entry.map_err(|e| e.to_string())?;
        let path = entry.path();
        if path.extension().and_then(|e| e.to_str()) != Some("jar") {
            continue;
        }
        let filename = entry.file_name().to_string_lossy().to_string();
        let size_bytes = entry.metadata().map(|m| m.len()).unwrap_or(0);
        let manifest_entry: Option<ManifestEntry> = manifest
            .entries
            .get(&filename)
            .cloned()
            .map(ManifestEntry::from);
        mods.push(InstalledMod {
            filename,
            size_bytes,
            project_id: manifest_entry.as_ref().map(|e| e.project_id.clone()),
            source: manifest_entry.map(|e| e.source),
        });
    }

    mods.sort_by_key(|installed| installed.filename.to_lowercase());
    Ok(mods)
}

#[tauri::command]
pub async fn install_mod(
    app: AppHandle,
    instance_id: String,
    download_url: String,
    filename: String,
    sha1: Option<String>,
    project_id: Option<String>,
) -> Result<(), String> {
    let _transfer = packs::hold(&instance_id)?;
    instances::get_instance(&instance_id)?;
    let filename = packs::safe_file_name(&filename)?;
    let sha1 = sha1.ok_or("El catálogo no proporciona la suma de verificación de este mod.")?;
    if !packs::allowed_url(&download_url) {
        return Err("El mod se descarga de un origen no admitido.".to_string());
    }
    let dest = mods_dir(&instance_id).join(&filename);
    let client = packs::public_client()?;
    download_file(&client, &download_url, &dest, Checksum::Sha1(&sha1)).await?;

    if let Some(pid) = project_id {
        record_manifest_entry(&instance_id, &filename, &pid, "modrinth")?;
    }

    use tauri::Emitter;
    let _ = app.emit("mods-changed", &instance_id);
    Ok(())
}

#[tauri::command]
pub fn remove_mod(app: AppHandle, instance_id: String, filename: String) -> Result<(), String> {
    let _transfer = packs::hold(&instance_id)?;
    instances::get_instance(&instance_id)?;
    let filename = packs::safe_file_name(&filename)?;
    let path = mods_dir(&instance_id).join(&filename);
    std::fs::remove_file(&path).map_err(|e| format!("No se pudo quitar el mod: {e}"))?;

    let mut manifest = load_manifest(&instance_id);
    manifest.entries.remove(&filename);
    let _ = save_manifest(&instance_id, &manifest);

    use tauri::Emitter;
    let _ = app.emit("mods-changed", &instance_id);
    Ok(())
}
