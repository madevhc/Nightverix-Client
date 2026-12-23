use serde::{Deserialize, Serialize};

use crate::minecraft::vanilla::{VersionManifestSummary, VersionSummary};

const VERSION_MANIFEST_URL: &str =
    "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";

#[derive(Deserialize)]
struct RawManifest {
    latest: RawLatest,
    versions: Vec<RawVersionEntry>,
}

#[derive(Deserialize, Serialize, Clone)]
#[serde(rename_all = "camelCase")]
struct RawLatest {
    release: String,
    snapshot: String,
}

#[derive(Deserialize, Clone)]
pub struct RawVersionEntry {
    id: String,
    #[serde(rename = "type")]
    kind: String,
    pub url: String,
    pub sha1: String,
    #[serde(rename = "releaseTime")]
    release_time: String,
}

async fn fetch_manifest() -> Result<RawManifest, String> {
    reqwest::Client::new()
        .get(VERSION_MANIFEST_URL)
        .send()
        .await
        .map_err(|e| format!("No se pudo contactar con Mojang: {e}"))?
        .json()
        .await
        .map_err(|e| format!("Respuesta inesperada del manifest de versiones: {e}"))
}

#[tauri::command]
pub async fn get_version_manifest() -> Result<VersionManifestSummary, String> {
    let raw = fetch_manifest().await?;

    Ok(VersionManifestSummary {
        latest_release: raw.latest.release,
        latest_snapshot: raw.latest.snapshot,
        versions: raw
            .versions
            .into_iter()
            .map(|v| VersionSummary {
                id: v.id,
                kind: v.kind,
                release_time: v.release_time,
            })
            .collect(),
    })
}

pub async fn find_version_entry(version_id: &str) -> Result<RawVersionEntry, String> {
    fetch_manifest()
        .await?
        .versions
        .into_iter()
        .find(|v| v.id == version_id)
        .ok_or_else(|| format!("La versión {version_id} no existe en el manifest de Mojang."))
}
