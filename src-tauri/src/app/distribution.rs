use serde::{Deserialize, Serialize};
use std::{collections::HashSet, time::Duration};
use tauri::utils::config::BundleType;
use tauri::utils::platform::bundle_type;
use tauri::{AppHandle, Emitter, State};
use tauri_plugin_updater::{Update, UpdaterExt};
use tokio::sync::Mutex;

const NEWS_URL: &str =
    "https://nightverixclient.netlify.app/.netlify/functions/launcher-content?resource=news";
const MAX_NEWS_BYTES: usize = 100_000;

#[derive(Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct NewsItem {
    pub id: String,
    pub tag: String,
    pub title: String,
    pub body: String,
    pub icon: String,
}

#[derive(Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
struct NewsDocument {
    schema_version: u32,
    items: Vec<NewsItem>,
}

#[derive(Serialize)]
pub struct NewsResponse {
    items: Vec<NewsItem>,
    cached: bool,
}

fn parse_news(bytes: &[u8]) -> Result<NewsDocument, String> {
    if bytes.len() > MAX_NEWS_BYTES {
        return Err("Noticias demasiado grandes".into());
    }
    let doc: NewsDocument =
        serde_json::from_slice(bytes).map_err(|_| "Formato de noticias no válido")?;
    if doc.schema_version != 1 || doc.items.len() > 12 {
        return Err("Versión o cantidad de noticias no válida".into());
    }
    let mut ids = HashSet::new();
    for item in &doc.items {
        for (text, max) in [
            (&item.id, 64),
            (&item.tag, 32),
            (&item.title, 100),
            (&item.body, 500),
        ] {
            if text.trim().is_empty() || text.chars().count() > max {
                return Err("Campos de noticias no válidos".into());
            }
        }
        if !ids.insert(&item.id)
            || !["news", "account", "bolt", "puzzle"].contains(&item.icon.as_str())
        {
            return Err("Identificador o icono de noticia no válido".into());
        }
    }
    Ok(doc)
}

async fn fetch_news() -> Result<(NewsDocument, Vec<u8>), String> {
    let client = reqwest::Client::builder()
        .timeout(Duration::from_secs(12))
        .https_only(true)
        .build()
        .map_err(|e| e.to_string())?;
    let mut response = client
        .get(NEWS_URL)
        .header("Accept", "application/json")
        .send()
        .await
        .map_err(|e| e.to_string())?
        .error_for_status()
        .map_err(|e| e.to_string())?;
    let mut bytes = Vec::new();
    while let Some(chunk) = response.chunk().await.map_err(|e| e.to_string())? {
        if bytes.len() + chunk.len() > MAX_NEWS_BYTES {
            return Err("Noticias demasiado grandes".into());
        }
        bytes.extend_from_slice(&chunk);
    }
    Ok((parse_news(&bytes)?, bytes))
}

#[tauri::command]
pub async fn get_launcher_news() -> Result<NewsResponse, String> {
    let cache = crate::app::storage::app_data_dir().join("launcher-news-cache.json");
    match fetch_news().await {
        Ok((doc, bytes)) => {
            let _ = tokio::fs::write(&cache, bytes).await;
            Ok(NewsResponse {
                items: doc.items,
                cached: false,
            })
        }
        Err(_) => {
            let doc = tokio::fs::read(&cache)
                .await
                .ok()
                .and_then(|bytes| parse_news(&bytes).ok());
            doc.map(|doc| NewsResponse {
                items: doc.items,
                cached: true,
            })
            .ok_or_else(|| {
                "No se pudieron cargar las noticias. Puedes seguir usando el launcher.".into()
            })
        }
    }
}

#[derive(Default)]
pub struct UpdateState(pub Mutex<Option<Update>>);

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
pub struct UpdateInfo {
    version: String,
    notes: String,
    can_install: bool,
}

fn can_install() -> bool {
    let installed_copy =
        cfg!(target_os = "windows") || matches!(bundle_type(), Some(BundleType::Deb));
    installed_copy && !cfg!(debug_assertions) && std::env::var_os("NIGHTVERIX_DATA_DIR").is_none()
}

#[tauri::command]
pub async fn check_launcher_update(
    app: AppHandle,
    state: State<'_, UpdateState>,
) -> Result<Option<UpdateInfo>, String> {
    let mut pending = state
        .0
        .try_lock()
        .map_err(|_| "Hay otra operación de actualización en curso")?;
    *pending = None;
    let update = app
        .updater_builder()
        .timeout(Duration::from_secs(15))
        .build()
        .map_err(|e| e.to_string())?
        .check()
        .await
        .map_err(|_| "No se pudo comprobar la actualización. Inténtalo de nuevo más tarde.")?;
    let info = update.as_ref().map(|u| UpdateInfo {
        version: u.version.clone(),
        notes: u.body.clone().unwrap_or_default(),
        can_install: can_install(),
    });
    *pending = update;
    Ok(info)
}

#[derive(Clone, Serialize)]
#[serde(rename_all = "camelCase")]
struct UpdateProgress {
    downloaded: u64,
    total: Option<u64>,
    stage: &'static str,
}

#[tauri::command]
pub async fn install_launcher_update(
    app: AppHandle,
    state: State<'_, UpdateState>,
) -> Result<(), String> {
    if !can_install() {
        return Err("La instalación automática está disponible en la versión instalada de Windows, no en el entorno de desarrollo portátil.".into());
    }
    if !crate::game::process::list_running_instances().is_empty() {
        return Err("Cierra Minecraft antes de actualizar el launcher.".into());
    }
    let pending = state
        .0
        .try_lock()
        .map_err(|_| "Hay otra operación de actualización en curso")?;
    let update = pending
        .as_ref()
        .ok_or("Comprueba primero si hay actualizaciones")?;
    let mut update = update.clone();
    update.timeout = Some(Duration::from_secs(1800));
    let mut downloaded = 0;
    let bytes = update
        .download(
            |size, total| {
                downloaded += size as u64;
                let _ = app.emit(
                    "launcher-update-progress",
                    UpdateProgress {
                        downloaded,
                        total,
                        stage: "download",
                    },
                );
            },
            || {},
        )
        .await
        .map_err(|e| format!("No se pudo descargar o verificar la actualización: {e}"))?;
    if !crate::game::process::list_running_instances().is_empty() {
        return Err(
            "Minecraft se ha iniciado durante la descarga. Ciérralo y vuelve a actualizar.".into(),
        );
    }
    let _ = app.emit(
        "launcher-update-progress",
        UpdateProgress {
            downloaded,
            total: Some(downloaded),
            stage: "install",
        },
    );
    update
        .install(bytes)
        .map_err(|e| format!("No se pudo instalar la actualización: {e}"))?;
    // En Windows es el instalador quien cierra y vuelve a abrir el launcher.
    app.restart()
}

#[cfg(test)]
mod tests {
    use super::*;
    fn item() -> serde_json::Value {
        serde_json::json!({"id":"one","tag":"Novedad","title":"Título","body":"Texto","icon":"news"})
    }
    #[test]
    fn news_accepts_empty_and_plain_text() {
        assert!(parse_news(br#"{"schemaVersion":1,"items":[]}"#).is_ok());
        let mut i = item();
        i["body"] = "<script>text, never HTML</script>".into();
        let bytes =
            serde_json::to_vec(&serde_json::json!({"schemaVersion":1,"items":[i]})).unwrap();
        assert!(parse_news(&bytes).is_ok());
    }
    #[test]
    fn news_rejects_bad_documents() {
        for doc in [
            serde_json::json!({"schemaVersion":2,"items":[]}),
            serde_json::json!({"schemaVersion":1,"items":[item(),item()]}),
            serde_json::json!({"schemaVersion":1,"items":[{"title":"missing fields"}]}),
        ] {
            assert!(parse_news(&serde_json::to_vec(&doc).unwrap()).is_err());
        }
        assert!(parse_news(&vec![b' '; MAX_NEWS_BYTES + 1]).is_err());
        assert!(parse_news(b"<html>not an API</html>").is_err());
    }
}
