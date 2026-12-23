use serde::{Deserialize, Serialize};
use std::path::PathBuf;
use tauri::Manager;

use crate::app::storage;
use crate::game::download::{download_file, emit_progress, fetch_maven_sha1, Checksum};
use crate::game::instances;
use crate::game::paths::libraries_dir;
use crate::minecraft::vanilla::maven_path_from_name;

const FABRIC_META: &str = "https://meta.fabricmc.net/v2";

#[derive(Deserialize)]
struct LoaderListEntry {
    loader: LoaderInfo,
}
#[derive(Deserialize)]
struct LoaderInfo {
    version: String,
    stable: bool,
}

#[derive(Deserialize)]
struct FabricProfile {
    #[serde(rename = "mainClass")]
    main_class: String,
    libraries: Vec<FabricLibraryRaw>,
}

#[derive(Deserialize)]
struct FabricLibraryRaw {
    name: String,
    url: String,
    #[serde(default)]
    sha1: Option<String>,
}

#[derive(Serialize, Deserialize, Clone)]
#[serde(rename_all = "camelCase")]
pub struct FabricCache {
    pub main_class: String,
    pub library_paths: Vec<String>,
}

fn fabric_cache_path(instance_id: &str) -> PathBuf {
    instances::instance_game_dir(instance_id).join("fabric-cache.json")
}

#[derive(Deserialize, Serialize, Clone)]
#[serde(rename_all = "camelCase")]
pub struct LoaderVersionOption {
    pub version: String,
    pub stable: bool,
}

#[tauri::command]
pub async fn get_fabric_loader_versions(
    game_version: String,
) -> Result<Vec<LoaderVersionOption>, String> {
    let client = reqwest::Client::new();
    let url = format!("{FABRIC_META}/versions/loader/{}", urlencode(&game_version));
    let entries: Vec<LoaderListEntry> = client
        .get(&url)
        .send()
        .await
        .map_err(|e| format!("No se pudo contactar con Fabric Meta: {e}"))?
        .json()
        .await
        .map_err(|e| format!("Respuesta inesperada de Fabric Meta: {e}"))?;

    if entries.is_empty() {
        return Err(format!(
            "No hay versiones de Fabric Loader disponibles para Minecraft {game_version}."
        ));
    }

    Ok(entries
        .into_iter()
        .map(|e| LoaderVersionOption {
            version: e.loader.version,
            stable: e.loader.stable,
        })
        .collect())
}

async fn latest_stable_loader(
    client: &reqwest::Client,
    game_version: &str,
) -> Result<String, String> {
    let url = format!("{FABRIC_META}/versions/loader/{}", urlencode(game_version));
    let entries: Vec<LoaderListEntry> = client
        .get(&url)
        .send()
        .await
        .map_err(|e| format!("No se pudo contactar con Fabric Meta: {e}"))?
        .json()
        .await
        .map_err(|e| format!("Respuesta inesperada de Fabric Meta: {e}"))?;

    entries
        .iter()
        .find(|e| e.loader.stable)
        .or_else(|| entries.first())
        .map(|e| e.loader.version.clone())
        .ok_or_else(|| {
            format!(
                "No hay ninguna versión de Fabric Loader disponible para Minecraft {game_version}."
            )
        })
}

fn urlencode(s: &str) -> String {
    s.replace(' ', "%20")
}

pub async fn install(
    app: &tauri::AppHandle,
    client: &reqwest::Client,
    instance_id: &str,
    game_version: &str,
    loader_version: Option<&str>,
) -> Result<(), String> {
    emit_progress(app, "fabric", 0, 1, "Resolviendo versión de Fabric Loader…");
    let loader_version = match loader_version {
        Some(v) => v.to_string(),
        None => latest_stable_loader(client, game_version).await?,
    };

    let profile_url = format!(
        "{FABRIC_META}/versions/loader/{}/{}/profile/json",
        urlencode(game_version),
        urlencode(&loader_version)
    );
    let profile: FabricProfile = client
        .get(&profile_url)
        .send()
        .await
        .map_err(|e| format!("No se pudo descargar el perfil de Fabric: {e}"))?
        .json()
        .await
        .map_err(|e| format!("Respuesta inesperada del perfil de Fabric: {e}"))?;

    let total = profile.libraries.len() as u64;
    let mut library_paths = Vec::with_capacity(profile.libraries.len());

    for (idx, lib) in profile.libraries.iter().enumerate() {
        emit_progress(app, "fabric", idx as u64, total, &lib.name);
        let rel_path = maven_path_from_name(&lib.name);
        let base = lib.url.trim_end_matches('/');
        let url = format!("{base}/{rel_path}");
        let dest = libraries_dir().join(&rel_path);
        let sha1 = match &lib.sha1 {
            Some(sha1) => sha1.clone(),
            None => fetch_maven_sha1(client, &url).await?,
        };
        download_file(client, &url, &dest, Checksum::Sha1(&sha1)).await?;
        library_paths.push(rel_path);
    }

    let cache = FabricCache {
        main_class: profile.main_class,
        library_paths,
    };
    storage::write_json(&fabric_cache_path(instance_id), &cache).map_err(|e| e.to_string())?;

    Ok(())
}

pub const NIGHTVERIX_UI_MC_VERSION: &str = "1.21.11";
const FABRIC_API_VERSION: &str = "0.141.6+1.21.11";
const HUD_MOD_FILENAME: &str = "nightverix-hud.jar";

pub fn nightverix_ui_supported(loader: &str, version_id: &str) -> bool {
    loader == "fabric" && version_id == NIGHTVERIX_UI_MC_VERSION
}

pub fn sync_nightverix_ui_mod(app: &tauri::AppHandle, instance_id: &str, enabled: bool) {
    let dest = crate::content::mods::mods_dir(instance_id).join(HUD_MOD_FILENAME);

    if !enabled {
        let _ = std::fs::remove_file(&dest);
        return;
    }

    let Ok(resource_dir) = app.path().resource_dir() else {
        return;
    };
    let bundled_jar = resource_dir.join("mods").join(HUD_MOD_FILENAME);
    if !bundled_jar.is_file() {
        return;
    }
    let _ = std::fs::copy(&bundled_jar, &dest);
}

pub async fn ensure_fabric_api(client: &reqwest::Client, instance_id: &str) -> Result<(), String> {
    let filename = format!("fabric-api-{FABRIC_API_VERSION}.jar");
    let dest = crate::content::mods::mods_dir(instance_id).join(&filename);
    if dest.is_file() {
        return Ok(());
    }
    let url = format!(
        "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/{FABRIC_API_VERSION}/{filename}"
    );
    let sha1 = fetch_maven_sha1(client, &url).await?;
    download_file(client, &url, &dest, Checksum::Sha1(&sha1)).await
}

pub fn load_cache(instance_id: &str) -> Result<FabricCache, String> {
    storage::read_json(&fabric_cache_path(instance_id)).ok_or_else(|| {
        "Faltan archivos de Fabric para esta instancia. Vuelve a descargarla.".to_string()
    })
}
