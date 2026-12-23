use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::path::PathBuf;

use base64::Engine;

use crate::account::skins::{self, SkinAndCapes};
use crate::app::platform::now_unix;
use crate::app::storage;

#[derive(Serialize, Deserialize, Clone)]
#[serde(rename_all = "camelCase")]
struct SavedSkinEntry {
    id: String,
    name: String,
    variant: String,
    added_at: i64,
}

#[derive(Serialize, Clone)]
#[serde(rename_all = "camelCase")]
pub struct SavedSkin {
    pub id: String,
    pub name: String,
    pub variant: String,
    pub added_at: i64,
    pub image_data_url: String,
}

#[derive(Serialize, Deserialize, Default)]
struct LibraryFile {
    #[serde(default)]
    accounts: HashMap<String, Vec<SavedSkinEntry>>,
}

fn validate_account(id: &str) -> Result<(), String> {
    if id.is_empty()
        || id.len() > 100
        || !id
            .bytes()
            .all(|b| b.is_ascii_alphanumeric() || b == b'-' || b == b'_')
    {
        return Err("Identificador de biblioteca inválido.".into());
    }
    Ok(())
}

fn manifest_path() -> PathBuf {
    storage::app_data_dir().join("skin_library.json")
}

fn account_dir(account_id: &str) -> PathBuf {
    let dir = storage::app_data_dir()
        .join("skin_library")
        .join(account_id);
    let _ = std::fs::create_dir_all(&dir);
    dir
}

fn skin_file_path(account_id: &str, skin_id: &str) -> PathBuf {
    account_dir(account_id).join(format!("{skin_id}.png"))
}

fn load_library() -> LibraryFile {
    storage::read_json(&manifest_path()).unwrap_or_default()
}

fn save_library(file: &LibraryFile) -> Result<(), String> {
    storage::write_json(&manifest_path(), file).map_err(|e| e.to_string())
}

fn to_data_url(bytes: &[u8]) -> String {
    format!(
        "data:image/png;base64,{}",
        base64::engine::general_purpose::STANDARD.encode(bytes)
    )
}

fn entry_to_saved_skin(account_id: &str, entry: SavedSkinEntry) -> Result<SavedSkin, String> {
    let bytes = std::fs::read(skin_file_path(account_id, &entry.id))
        .map_err(|e| format!("No se pudo leer la skin guardada '{}': {e}", entry.name))?;
    Ok(SavedSkin {
        id: entry.id,
        name: entry.name,
        variant: entry.variant,
        added_at: entry.added_at,
        image_data_url: to_data_url(&bytes),
    })
}

fn store_new_skin(
    account_id: &str,
    name: String,
    variant: &str,
    bytes: Vec<u8>,
) -> Result<SavedSkin, String> {
    validate_account(account_id)?;
    skins::normalize_variant(variant)?;
    crate::account::local_skins::validate_png(&bytes, variant)?;
    let id = uuid::Uuid::new_v4().to_string();
    std::fs::write(skin_file_path(account_id, &id), &bytes)
        .map_err(|e| format!("No se pudo guardar la skin en disco: {e}"))?;

    let entry = SavedSkinEntry {
        id,
        name,
        variant: variant.to_string(),
        added_at: now_unix(),
    };

    validate_account(account_id)?;
    let mut library = load_library();
    library
        .accounts
        .entry(account_id.to_string())
        .or_default()
        .push(entry.clone());
    save_library(&library)?;

    entry_to_saved_skin(account_id, entry)
}

#[tauri::command]
pub fn list_saved_skins(account_id: String) -> Result<Vec<SavedSkin>, String> {
    validate_account(&account_id)?;
    let library = load_library();
    let entries = library
        .accounts
        .get(&account_id)
        .cloned()
        .unwrap_or_default();
    entries
        .into_iter()
        .map(|entry| entry_to_saved_skin(&account_id, entry))
        .collect()
}

#[tauri::command]
pub fn add_skin_to_library_from_file(
    account_id: String,
    file_path: String,
    name: String,
    variant: String,
) -> Result<SavedSkin, String> {
    let variant = skins::normalize_variant(&variant)?;
    let bytes = crate::account::local_skins::read_png(&file_path, variant)?;
    store_new_skin(&account_id, name, variant, bytes)
}

#[tauri::command]
pub async fn add_current_skin_to_library(
    account_id: String,
    name: String,
) -> Result<SavedSkin, String> {
    validate_account(&account_id)?;
    if account_id == crate::account::local_skins::ACCOUNT_ID {
        let (bytes, variant) = crate::account::local_skins::current_bytes()?;
        return store_new_skin(&account_id, name, &variant, bytes);
    }
    let info: SkinAndCapes = skins::get_skin_info(account_id.clone()).await?;
    let url = info
        .skin
        .url
        .ok_or_else(|| "No tenés una skin personalizada equipada para guardar.".to_string())?;

    let client = reqwest::Client::new();
    let bytes = client
        .get(&url)
        .send()
        .await
        .map_err(|e| format!("No se pudo descargar la skin actual: {e}"))?
        .bytes()
        .await
        .map_err(|e| format!("No se pudo leer la skin descargada: {e}"))?
        .to_vec();

    store_new_skin(&account_id, name, &info.skin.variant, bytes)
}

#[tauri::command]
pub async fn wear_saved_skin(account_id: String, skin_id: String) -> Result<SkinAndCapes, String> {
    let variant = {
        validate_account(&account_id)?;
        let library = load_library();
        library
            .accounts
            .get(&account_id)
            .and_then(|entries| entries.iter().find(|e| e.id == skin_id))
            .map(|e| e.variant.clone())
            .ok_or_else(|| "Esa skin ya no está en la biblioteca.".to_string())?
    };

    let bytes = std::fs::read(skin_file_path(&account_id, &skin_id))
        .map_err(|e| format!("No se pudo leer la skin guardada: {e}"))?;

    skins::upload_skin_bytes(&account_id, bytes, &variant).await
}

#[tauri::command]
pub fn rename_saved_skin(account_id: String, skin_id: String, name: String) -> Result<(), String> {
    validate_account(&account_id)?;
    let mut library = load_library();
    let entries = library
        .accounts
        .get_mut(&account_id)
        .ok_or_else(|| "Esa skin ya no está en la biblioteca.".to_string())?;
    let entry = entries
        .iter_mut()
        .find(|e| e.id == skin_id)
        .ok_or_else(|| "Esa skin ya no está en la biblioteca.".to_string())?;
    entry.name = name;
    save_library(&library)
}

#[tauri::command]
pub fn delete_saved_skin(account_id: String, skin_id: String) -> Result<(), String> {
    uuid::Uuid::parse_str(&skin_id).map_err(|_| "Identificador de skin inválido".to_string())?;
    validate_account(&account_id)?;
    let mut library = load_library();
    if let Some(entries) = library.accounts.get_mut(&account_id) {
        entries.retain(|e| e.id != skin_id);
    }
    save_library(&library)?;
    let _ = std::fs::remove_file(skin_file_path(&account_id, &skin_id));
    Ok(())
}
