use serde::{Deserialize, Serialize};

use crate::content::mods::{mods_dir, record_manifest_entry};
use crate::content::packs;
use crate::game::download::{download_file, Checksum};
use crate::game::instances;

const CURSEFORGE_API_KEY: &str = env!("CURSEFORGE_API_KEY");

const CURSEFORGE_API: &str = "https://api.curseforge.com/v1";
const MINECRAFT_GAME_ID: u32 = 432;
const MODS_CLASS_ID: u32 = 6;

fn api_key() -> Result<&'static str, String> {
    if CURSEFORGE_API_KEY.is_empty() {
        return Err("CurseForge no está configurado en esta compilación.".to_string());
    }
    Ok(CURSEFORGE_API_KEY)
}

fn http_client() -> Result<reqwest::Client, String> {
    reqwest::Client::builder()
        .user_agent("NightverixClient/1.0.0")
        .default_headers({
            let mut headers = reqwest::header::HeaderMap::new();
            headers.insert(
                "x-api-key",
                reqwest::header::HeaderValue::from_str(api_key()?)
                    .map_err(|e| format!("API key de CurseForge inválida: {e}"))?,
            );
            headers.insert(
                "Accept",
                reqwest::header::HeaderValue::from_static("application/json"),
            );
            headers
        })
        .build()
        .map_err(|e| format!("Error al crear el cliente HTTP: {e}"))
}

fn loader_type_id(loader: &str) -> u32 {
    match loader {
        "forge" => 1,
        "fabric" => 4,
        "quilt" => 5,
        "neoforge" => 6,
        _ => 0,
    }
}

fn sort_field_id(sort_by: &str) -> u32 {
    match sort_by {
        "downloads" => 6,
        "updated" => 3,
        "newest" => 3,
        _ => 2,
    }
}

#[derive(Serialize, Clone)]
#[serde(rename_all = "camelCase")]
pub struct CurseForgeMod {
    pub id: u32,
    pub slug: String,
    pub title: String,
    pub summary: String,
    pub download_count: u64,
    pub icon_url: Option<String>,
    pub author: String,
    pub categories: Vec<String>,
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
pub struct CurseForgeSearchResult {
    pub hits: Vec<CurseForgeMod>,
    pub total_hits: u64,
}

#[derive(Deserialize)]
struct RawMod {
    id: u32,
    slug: String,
    name: String,
    summary: String,
    #[serde(rename = "downloadCount")]
    download_count: u64,
    logo: Option<RawLogo>,
    authors: Vec<RawAuthor>,
    categories: Vec<RawCategory>,
}
#[derive(Deserialize)]
struct RawLogo {
    #[serde(rename = "thumbnailUrl")]
    thumbnail_url: Option<String>,
}
#[derive(Deserialize)]
struct RawAuthor {
    name: String,
}
#[derive(Deserialize)]
struct RawCategory {
    name: String,
}

impl From<RawMod> for CurseForgeMod {
    fn from(m: RawMod) -> Self {
        CurseForgeMod {
            id: m.id,
            slug: m.slug,
            title: m.name,
            summary: m.summary,
            download_count: m.download_count,
            icon_url: m.logo.and_then(|l| l.thumbnail_url),
            author: m
                .authors
                .first()
                .map(|a| a.name.clone())
                .unwrap_or_default(),
            categories: m.categories.into_iter().map(|c| c.name).collect(),
        }
    }
}

#[derive(Deserialize)]
struct SearchResponse {
    data: Vec<RawMod>,
    pagination: Pagination,
}
#[derive(Deserialize)]
struct Pagination {
    #[serde(rename = "totalCount")]
    total_count: u64,
}

#[derive(Deserialize)]
struct ModsResponse {
    data: Vec<RawMod>,
}

async fn error_for_status(res: reqwest::Response) -> String {
    let status = res.status();
    let body = res.text().await.unwrap_or_default();
    let hint = if status.as_u16() == 401 || status.as_u16() == 403 {
        " — revisa la clave de src-tauri/secrets/curseforge.key."
    } else {
        ""
    };
    format!("CurseForge devolvió un error ({status}){hint}: {body}")
}

#[tauri::command]
pub async fn search_curseforge_mods(
    query: String,
    loader: String,
    mc_version: String,
    sort_by: String,
    offset: u32,
) -> Result<CurseForgeSearchResult, String> {
    let client = http_client()?;

    let mut params: Vec<(&str, String)> = vec![
        ("gameId", MINECRAFT_GAME_ID.to_string()),
        ("classId", MODS_CLASS_ID.to_string()),
        ("searchFilter", query),
        ("sortField", sort_field_id(&sort_by).to_string()),
        ("sortOrder", "desc".to_string()),
        ("pageSize", "20".to_string()),
        ("index", offset.to_string()),
    ];
    if loader != "Cualquier loader" {
        params.push(("modLoaderType", loader_type_id(&loader).to_string()));
    }
    if mc_version != "Cualquier versión" {
        params.push(("gameVersion", mc_version));
    }

    let res = client
        .get(format!("{CURSEFORGE_API}/mods/search"))
        .query(&params)
        .send()
        .await
        .map_err(|e| format!("No se pudo contactar con CurseForge: {e}"))?;

    if !res.status().is_success() {
        return Err(error_for_status(res).await);
    }

    let data: SearchResponse = res
        .json()
        .await
        .map_err(|e| format!("Respuesta inesperada de CurseForge: {e}"))?;

    Ok(CurseForgeSearchResult {
        hits: data.data.into_iter().map(CurseForgeMod::from).collect(),
        total_hits: data.pagination.total_count,
    })
}

#[tauri::command]
pub async fn get_curseforge_mods_by_ids(ids: Vec<u32>) -> Result<Vec<CurseForgeMod>, String> {
    if ids.is_empty() {
        return Ok(vec![]);
    }
    let client = http_client()?;

    let res = client
        .post(format!("{CURSEFORGE_API}/mods"))
        .json(&serde_json::json!({ "modIds": ids }))
        .send()
        .await
        .map_err(|e| format!("No se pudo contactar con CurseForge: {e}"))?;

    if !res.status().is_success() {
        return Err(error_for_status(res).await);
    }

    let data: ModsResponse = res
        .json()
        .await
        .map_err(|e| format!("Respuesta inesperada de CurseForge: {e}"))?;

    Ok(data.data.into_iter().map(CurseForgeMod::from).collect())
}

#[derive(Deserialize)]
struct FileListResponse {
    data: Vec<RawFile>,
}

#[derive(Deserialize)]
struct RawFile {
    #[serde(rename = "fileName")]
    file_name: String,
    #[serde(rename = "downloadUrl")]
    download_url: Option<String>,
    hashes: Vec<RawHash>,
}
#[derive(Deserialize)]
struct RawHash {
    value: String,
    algo: u32,
}

impl RawFile {
    fn sha1(&self) -> Option<&str> {
        self.hashes
            .iter()
            .find(|h| h.algo == 1)
            .map(|h| h.value.as_str())
    }
}

#[tauri::command]
pub async fn install_curseforge_mod(
    app: tauri::AppHandle,
    instance_id: String,
    mod_id: u32,
    game_version: String,
    loader: String,
) -> Result<(), String> {
    let _transfer = packs::hold(&instance_id)?;
    instances::get_instance(&instance_id)?;
    let client = http_client()?;

    let params: Vec<(&str, String)> = vec![
        ("gameVersion", game_version),
        ("modLoaderType", loader_type_id(&loader).to_string()),
    ];
    let res = client
        .get(format!("{CURSEFORGE_API}/mods/{mod_id}/files"))
        .query(&params)
        .send()
        .await
        .map_err(|e| format!("No se pudo contactar con CurseForge: {e}"))?;

    if !res.status().is_success() {
        return Err(error_for_status(res).await);
    }

    let files: FileListResponse = res
        .json()
        .await
        .map_err(|e| format!("Respuesta inesperada de CurseForge: {e}"))?;

    let best = files
        .data
        .into_iter()
        .find(|f| f.download_url.is_some())
        .ok_or_else(|| {
            "Este mod no tiene ninguna versión compatible con descarga automática para esta \
             instancia — puede que el autor haya desactivado las descargas de terceros, o que no \
             haya build para esa versión/loader. Instálalo manualmente desde curseforge.com y \
             colócalo en la carpeta de mods de la instancia."
                .to_string()
        })?;

    let sha1 = best
        .sha1()
        .ok_or("CurseForge no proporciona la suma de verificación de este mod.")?;
    let download_url = best
        .download_url
        .as_deref()
        .filter(|url| packs::allowed_url(url))
        .ok_or("El mod se descarga de un origen no admitido.")?;
    let filename = packs::safe_file_name(&best.file_name)?;

    let dest = mods_dir(&instance_id).join(&filename);
    download_file(
        &packs::public_client()?,
        download_url,
        &dest,
        Checksum::Sha1(sha1),
    )
    .await?;
    record_manifest_entry(&instance_id, &filename, &mod_id.to_string(), "curseforge")?;

    use tauri::Emitter;
    let _ = app.emit("mods-changed", &instance_id);
    Ok(())
}

pub(crate) async fn pack_api(
    path: &str,
    body: Option<serde_json::Value>,
) -> Result<serde_json::Value, String> {
    let client = reqwest::Client::builder()
        .user_agent("NightverixClient/0.1.4 packs")
        .timeout(std::time::Duration::from_secs(60))
        .redirect(reqwest::redirect::Policy::none())
        .build()
        .map_err(|e| e.to_string())?;
    let url = format!("{CURSEFORGE_API}/{path}");
    let request = if let Some(body) = body {
        client.post(url).json(&body)
    } else {
        client.get(url)
    };
    let response = request
        .header("x-api-key", api_key()?)
        .send()
        .await
        .map_err(|e| e.to_string())?;
    if !response.status().is_success() {
        return Err(error_for_status(response).await);
    }
    response.json().await.map_err(|e| e.to_string())
}
