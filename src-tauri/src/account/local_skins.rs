use crate::account::skins::{SkinAndCapes, SkinInfo};
use crate::app::storage;
use crate::game::instances;
use base64::Engine;
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use sha1::{Digest, Sha1};
use std::{fs, io::Read, path::Path, sync::Mutex};

pub const ACCOUNT_ID: &str = "nightverix-local";
const MAX_PNG: usize = 1024 * 1024;
const MOD_FILE: &str = "nightverix-CustomSkinLoader-15.0.1.jar";
const MOD_HASH: &str = "ab8dd841cafc3b4ecbf0250d3f5aee8a1fdb506a";
const MOD_URL: &str = "https://cdn.modrinth.com/data/idMHQ4n2/versions/OLaesh5y/CustomSkinLoader_Universal-15.0.1.jar";
const ENTRY: &str = "NightverixLocal";
const MARKER: &str = ".nightverix-local-skin.json";
static WRITE_LOCK: Mutex<()> = Mutex::new(());
static INSTALL_LOCK: tokio::sync::Mutex<()> = tokio::sync::Mutex::const_new(());

#[derive(Serialize, Deserialize)]
struct LocalSkin {
    png: String,
    variant: String,
}

pub fn validate_png(bytes: &[u8], variant: &str) -> Result<(), String> {
    crate::account::skins::normalize_variant(variant)?;
    if bytes.len() > MAX_PNG {
        return Err("La skin no puede superar 1 MB.".into());
    }
    let decoder = png::Decoder::new(std::io::Cursor::new(bytes));
    let mut reader = decoder
        .read_info()
        .map_err(|_| "El archivo no es un PNG válido.".to_string())?;
    let info = reader.info();
    if info.width != 64 || (info.height != 64 && info.height != 32) {
        return Err("Usa una skin de 64×64 o una skin clásica de 64×32 píxeles.".into());
    }
    if variant == "slim" && info.height != 64 {
        return Err("Las skins slim deben medir 64×64 píxeles.".into());
    }
    let mut output = vec![0; reader.output_buffer_size()];
    reader
        .next_frame(&mut output)
        .map_err(|_| "El PNG está dañado o incompleto.".to_string())?;
    Ok(())
}

pub fn read_png(path: &str, variant: &str) -> Result<Vec<u8>, String> {
    let mut bytes = Vec::new();
    fs::File::open(path)
        .map_err(|e| e.to_string())?
        .take((MAX_PNG + 1) as u64)
        .read_to_end(&mut bytes)
        .map_err(|e| e.to_string())?;
    validate_png(&bytes, variant)?;
    Ok(bytes)
}

fn atomic_write(path: &Path, bytes: &[u8]) -> Result<(), String> {
    let parent = path.parent().ok_or("Ruta inválida")?;
    fs::create_dir_all(parent).map_err(|e| e.to_string())?;
    let temp = parent.join(format!(".nightverix-{}.tmp", uuid::Uuid::new_v4()));
    fs::write(&temp, bytes).map_err(|e| e.to_string())?;
    if let Err(e) = fs::rename(&temp, path) {
        let _ = fs::remove_file(temp);
        return Err(e.to_string());
    }
    Ok(())
}
fn current() -> Result<Option<LocalSkin>, String> {
    let path = storage::app_data_dir().join("local-skin.json");
    if !path.exists() {
        return Ok(None);
    }
    serde_json::from_slice(&fs::read(path).map_err(|e| e.to_string())?)
        .map(Some)
        .map_err(|e| format!("No se pudo leer la skin local: {e}"))
}
pub fn current_bytes() -> Result<(Vec<u8>, String), String> {
    let skin = current()?.ok_or("No hay una skin local equipada.")?;
    let bytes = base64::engine::general_purpose::STANDARD
        .decode(skin.png)
        .map_err(|e| e.to_string())?;
    validate_png(&bytes, &skin.variant)?;
    Ok((bytes, skin.variant))
}
pub fn info() -> Result<SkinAndCapes, String> {
    let skin = current()?;
    Ok(SkinAndCapes {
        skin: SkinInfo {
            url: skin
                .as_ref()
                .map(|s| format!("data:image/png;base64,{}", s.png)),
            variant: skin.map(|s| s.variant).unwrap_or_else(|| "classic".into()),
        },
        capes: vec![],
    })
}
pub fn equip(bytes: &[u8], variant: &str) -> Result<SkinAndCapes, String> {
    validate_png(bytes, variant)?;
    let _guard = WRITE_LOCK.lock().map_err(|e| e.to_string())?;
    let skin = LocalSkin {
        png: base64::engine::general_purpose::STANDARD.encode(bytes),
        variant: variant.into(),
    };
    atomic_write(
        &storage::app_data_dir().join("local-skin.json"),
        &serde_json::to_vec(&skin).map_err(|e| e.to_string())?,
    )?;
    info()
}
pub fn variant(next: &str) -> Result<SkinAndCapes, String> {
    let (bytes, _) = current_bytes()?;
    equip(&bytes, next)
}
pub fn reset() -> Result<(), String> {
    let _guard = WRITE_LOCK.lock().map_err(|e| e.to_string())?;
    let path = storage::app_data_dir().join("local-skin.json");
    if path.exists() {
        fs::remove_file(path).map_err(|e| e.to_string())?;
    }
    Ok(())
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
pub struct InstanceSkinState {
    instance_id: String,
    enabled: bool,
}
#[tauri::command]
pub fn get_local_skin_instances() -> Vec<InstanceSkinState> {
    instances::list_instances()
        .iter()
        .map(|i| InstanceSkinState {
            instance_id: i.id.clone(),
            enabled: storage::read_json::<bool>(&instances::instance_game_dir(&i.id).join(MARKER))
                .unwrap_or(false),
        })
        .collect()
}
fn hash(bytes: &[u8]) -> String {
    hex::encode(Sha1::digest(bytes))
}

fn configure(root: &Path, variant: Option<&str>) -> Result<(), String> {
    let path = root.join("CustomSkinLoader.json");
    let original = if path.exists() {
        Some(fs::read(&path).map_err(|e| e.to_string())?)
    } else {
        None
    };
    if original.is_none() && variant.is_none() {
        return Ok(());
    }
    let mut config: Value = match &original {
        Some(bytes) => serde_json::from_slice(bytes).map_err(|_| {
            "CustomSkinLoader.json no es válido. Corrígelo antes de activar la skin local."
                .to_string()
        })?,
        None => json!({"loadlist":[{"name":"Mojang","type":"MojangAPI"}]}),
    };
    let obj = config
        .as_object_mut()
        .ok_or("Configuración de skins inválida")?;
    let list = obj
        .entry("loadlist")
        .or_insert_with(|| json!([]))
        .as_array_mut()
        .ok_or("loadlist de CustomSkinLoader no es una lista")?;
    list.retain(|entry| entry.get("name").and_then(Value::as_str) != Some(ENTRY));
    if let Some(model) = variant {
        list.insert(0,json!({"name":ENTRY,"type":"Legacy","skin":"NightverixLocal/{USERNAME}.png","model":if model=="slim" {"slim"} else {"default"},"checkPNG":true}));
    }
    let backup = root.join("CustomSkinLoader.json.before-nightverix");
    if !backup.exists() {
        if let Some(bytes) = original {
            atomic_write(&backup, &bytes)?;
        }
    }
    atomic_write(
        &path,
        &serde_json::to_vec_pretty(&config).map_err(|e| e.to_string())?,
    )
}

pub fn sync(root: &Path, username: &str, local: bool) -> Result<(), String> {
    if !storage::read_json::<bool>(&root.join(MARKER)).unwrap_or(false) {
        return Ok(());
    }
    let csl = root.join("CustomSkinLoader");
    if !local || current()?.is_none() {
        return configure(&csl, None);
    }
    if username.is_empty()
        || !username
            .bytes()
            .all(|b| b.is_ascii_alphanumeric() || b == b'_')
    {
        return Err("Nombre local inválido".into());
    }
    let mod_bytes = fs::read(root.join("mods").join(MOD_FILE)).map_err(|_| "Falta CustomSkinLoader. Reactiva la skin de esta instancia desde Cuenta → Perfil local.".to_string())?;
    if hash(&mod_bytes) != MOD_HASH {
        return Err(
            "CustomSkinLoader ha cambiado. Reactiva la integración desde Perfil local.".into(),
        );
    }
    let (bytes, model) = current_bytes()?;
    let own_dir = csl.join("NightverixLocal");
    if own_dir.exists() {
        for entry in fs::read_dir(&own_dir).map_err(|e| e.to_string())? {
            let path = entry.map_err(|e| e.to_string())?.path();
            if path.extension().and_then(|s| s.to_str()) == Some("png") && path.is_file() {
                fs::remove_file(path).map_err(|e| e.to_string())?;
            }
        }
    }
    atomic_write(&own_dir.join(format!("{username}.png")), &bytes)?;
    configure(&csl, Some(&model))
}

#[tauri::command]
pub async fn set_local_skin_instance(instance_id: String, enabled: bool) -> Result<(), String> {
    let _guard = INSTALL_LOCK.lock().await;
    let _transfer = crate::content::packs::hold(&instance_id)?;
    let instance = instances::get_instance(&instance_id)?;
    if crate::game::process::list_running_instances()
        .iter()
        .any(|i| i.instance_id == instance_id)
    {
        return Err("Cierra esta instancia antes de cambiar su integración de skins.".into());
    }
    let root = instances::instance_game_dir(&instance_id);
    let jar = root.join("mods").join(MOD_FILE);
    if !enabled {
        configure(&root.join("CustomSkinLoader"), None)?;
        if jar.exists() && hash(&fs::read(&jar).map_err(|e| e.to_string())?) == MOD_HASH {
            fs::remove_file(&jar).map_err(|e| e.to_string())?;
        }
        atomic_write(&root.join(MARKER), b"false")?;
        return Ok(());
    }
    if !["fabric", "forge", "neoforge"].contains(&instance.loader.as_str()) {
        return Err("Las skins locales dentro del juego requieren una instancia Fabric, Forge o NeoForge compatible.".into());
    }
    if !instance.installed {
        return Err("Descarga primero la instancia.".into());
    }
    let client = reqwest::Client::builder()
        .user_agent("Nightverix-Client/0.1.4 (local skins)")
        .timeout(std::time::Duration::from_secs(45))
        .build()
        .map_err(|e| e.to_string())?;
    let metadata: Value = client
        .get("https://api.modrinth.com/v2/version/OLaesh5y")
        .send()
        .await
        .map_err(|e| e.to_string())?
        .error_for_status()
        .map_err(|e| e.to_string())?
        .json()
        .await
        .map_err(|e| e.to_string())?;
    if !metadata["game_versions"]
        .as_array()
        .is_some_and(|v| v.iter().any(|x| x.as_str() == Some(&instance.version_id)))
        || !metadata["loaders"]
            .as_array()
            .is_some_and(|v| v.iter().any(|x| x.as_str() == Some(&instance.loader)))
    {
        return Err(format!(
            "CustomSkinLoader 15.0.1 no declara compatibilidad con {} {}.",
            instance.loader, instance.version_id
        ));
    }
    let mods = root.join("mods");
    fs::create_dir_all(&mods).map_err(|e| e.to_string())?;
    for entry in fs::read_dir(&mods).map_err(|e| e.to_string())? {
        let path = entry.map_err(|e| e.to_string())?.path();
        let name = path
            .file_name()
            .unwrap_or_default()
            .to_string_lossy()
            .to_lowercase();
        let contains_csl = if name.ends_with(".jar") && path != jar {
            fs::File::open(&path)
                .ok()
                .and_then(|f| zip::ZipArchive::new(f).ok())
                .is_some_and(|archive| {
                    archive
                        .file_names()
                        .any(|name| name.starts_with("customskinloader/"))
                })
        } else {
            false
        };
        if name.ends_with(".jar")
            && path != jar
            && (name.contains("customskinloader") || contains_csl)
        {
            return Err("Ya hay otro CustomSkinLoader en esta instancia. Quítalo desde Mods antes de activar la integración para evitar duplicados.".into());
        }
    }
    if jar.exists() && hash(&fs::read(&jar).map_err(|e| e.to_string())?) != MOD_HASH {
        return Err(
            "El archivo de integración existente ha sido modificado; no se sobrescribirá.".into(),
        );
    }
    let cache = storage::cache_dir().join(MOD_FILE);
    let mut bytes = fs::read(&cache).unwrap_or_default();
    if hash(&bytes) != MOD_HASH {
        let mut response = client
            .get(MOD_URL)
            .send()
            .await
            .map_err(|e| e.to_string())?
            .error_for_status()
            .map_err(|e| e.to_string())?;
        bytes.clear();
        while let Some(chunk) = response.chunk().await.map_err(|e| e.to_string())? {
            if bytes.len() + chunk.len() > 2 * 1024 * 1024 {
                return Err("Descarga de CustomSkinLoader demasiado grande".into());
            }
            bytes.extend_from_slice(&chunk);
        }
        if hash(&bytes) != MOD_HASH {
            return Err(
                "La descarga de CustomSkinLoader no supera la verificación de integridad.".into(),
            );
        }
        atomic_write(&cache, &bytes)?;
    }
    if crate::game::process::list_running_instances()
        .iter()
        .any(|i| i.instance_id == instance_id)
    {
        return Err("La instancia se ha abierto durante la descarga. Ciérrala y vuelve a activar la integración.".into());
    }
    atomic_write(&jar, &bytes)?;
    atomic_write(&root.join(MARKER), b"true")?;
    if let Err(e) = sync(
        &root,
        &crate::app::settings::get_offline_username()?,
        crate::account::auth::get_active_account().is_none(),
    ) {
        let _ = atomic_write(&root.join(MARKER), b"false");
        return Err(e);
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;
    fn png(width: u32, height: u32) -> Vec<u8> {
        let mut bytes = Vec::new();
        {
            let mut encoder = png::Encoder::new(&mut bytes, width, height);
            encoder.set_color(png::ColorType::Rgba);
            encoder
                .write_header()
                .unwrap()
                .write_image_data(&vec![255; (width * height * 4) as usize])
                .unwrap();
        }
        bytes
    }
    #[test]
    fn validates_skin_dimensions_model_and_corruption() {
        assert!(validate_png(&png(64, 64), "slim").is_ok());
        assert!(validate_png(&png(64, 32), "classic").is_ok());
        assert!(validate_png(&png(64, 32), "slim").is_err());
        assert!(validate_png(&png(32, 32), "classic").is_err());
        assert!(validate_png(&png(64, 64)[..40], "classic").is_err());
        assert!(validate_png(&vec![0; MAX_PNG + 1], "classic").is_err());
    }
    #[test]
    fn config_preserves_providers_and_removes_only_ours() {
        let dir = std::env::temp_dir().join(format!("nv-skin-test-{}", uuid::Uuid::new_v4()));
        fs::create_dir_all(&dir).unwrap();
        let path = dir.join("CustomSkinLoader.json");
        fs::write(&path,r#"{"loadlist":[{"name":"Personal","type":"Legacy","skin":"skins/{USERNAME}.png"}],"enableCape":false}"#).unwrap();
        configure(&dir, Some("slim")).unwrap();
        configure(&dir, Some("classic")).unwrap();
        let value: Value = serde_json::from_slice(&fs::read(&path).unwrap()).unwrap();
        assert_eq!(value["loadlist"].as_array().unwrap().len(), 2);
        assert_eq!(value["loadlist"][0]["model"], "default");
        assert_eq!(value["enableCape"], false);
        configure(&dir, None).unwrap();
        let value: Value = serde_json::from_slice(&fs::read(&path).unwrap()).unwrap();
        assert_eq!(value["loadlist"].as_array().unwrap().len(), 1);
        assert_eq!(value["loadlist"][0]["name"], "Personal");
        assert!(dir.join("CustomSkinLoader.json.before-nightverix").exists());
        fs::remove_dir_all(dir).unwrap();
    }

    #[tokio::test]
    async fn local_library_lifecycle_never_needs_a_microsoft_account() {
        let dir = std::env::temp_dir().join(format!("nv-local-lifecycle-{}", uuid::Uuid::new_v4()));
        fs::create_dir_all(&dir).unwrap();
        let _data_root = storage::test_support::DataRoot::new(&dir);
        let bytes = png(64, 64);
        let account = ACCOUNT_ID.to_string();
        let equipped = crate::account::skins::upload_skin_bytes(ACCOUNT_ID, bytes.clone(), "slim")
            .await
            .unwrap();
        assert_eq!(equipped.skin.variant, "slim");
        assert!(equipped
            .skin
            .url
            .unwrap()
            .starts_with("data:image/png;base64,"));
        let saved = crate::account::skin_library::add_current_skin_to_library(
            account.clone(),
            "Prueba".into(),
        )
        .await
        .unwrap();
        crate::account::skins::reset_skin(account.clone())
            .await
            .unwrap();
        assert!(info().unwrap().skin.url.is_none());
        crate::account::skin_library::wear_saved_skin(account.clone(), saved.id.clone())
            .await
            .unwrap();
        assert_eq!(current_bytes().unwrap().0, bytes);
        crate::account::skins::set_skin_variant(account.clone(), "classic".into())
            .await
            .unwrap();
        assert_eq!(info().unwrap().skin.variant, "classic");
        crate::account::skin_library::rename_saved_skin(
            account.clone(),
            saved.id.clone(),
            "Renombrada".into(),
        )
        .unwrap();
        assert_eq!(
            crate::account::skin_library::list_saved_skins(account.clone()).unwrap()[0].name,
            "Renombrada"
        );
        assert!(crate::account::skin_library::delete_saved_skin(
            account.clone(),
            "../../escape".into()
        )
        .is_err());
        assert!(crate::account::skin_library::list_saved_skins("../escape".into()).is_err());
        crate::account::skin_library::delete_saved_skin(account, saved.id).unwrap();
        assert!(
            crate::account::skin_library::list_saved_skins(ACCOUNT_ID.into())
                .unwrap()
                .is_empty()
        );
        assert!(info().unwrap().skin.url.is_some());
        fs::remove_dir_all(dir).unwrap();
    }
}
