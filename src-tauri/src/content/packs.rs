use crate::app::storage;
use crate::game::instances::{self, Instance};
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use sha1::{Digest, Sha1};
use sha2::Sha512;
use std::{
    collections::HashSet,
    fs::{self, File},
    io::{Read, Write},
    path::{Path, PathBuf},
    sync::{Mutex, OnceLock},
};
use tauri::{AppHandle, Emitter};
use zip::{write::SimpleFileOptions, ZipArchive, ZipWriter};

const MAX_FILES: usize = 100_000;
const MAX_TOTAL: u64 = 64 * 1024 * 1024 * 1024;
const MAX_FILE: u64 = 8 * 1024 * 1024 * 1024;
const MAX_JSON: u64 = 8 * 1024 * 1024;
static BUSY: OnceLock<Mutex<HashSet<String>>> = OnceLock::new();
pub(crate) struct Busy(String);
pub(crate) fn hold(id: &str) -> Result<Busy, String> {
    Busy::new(id)
}
impl Busy {
    fn new(id: &str) -> Result<Self, String> {
        if !BUSY
            .get_or_init(Default::default)
            .lock()
            .map_err(err)?
            .insert(id.into())
        {
            return Err("Ya hay una transferencia en curso.".into());
        }
        Ok(Self(id.into()))
    }
}
impl Drop for Busy {
    fn drop(&mut self) {
        if let Ok(mut set) = BUSY.get_or_init(Default::default).lock() {
            set.remove(&self.0);
        }
    }
}
fn err(e: impl std::fmt::Display) -> String {
    e.to_string()
}
fn progress(app: &Option<AppHandle>, detail: &str, current: usize, total: usize) {
    if let Some(app) = app {
        let _ = app.emit(
            "pack-progress",
            json!({"detail":detail,"current":current,"total":total}),
        );
    }
}

#[derive(Serialize, Deserialize, Clone, Debug)]
#[serde(rename_all = "camelCase")]
pub struct PackInfo {
    pub format: String,
    pub name: String,
    pub version_id: String,
    pub loader: String,
    pub loader_version: Option<String>,
    pub file_count: usize,
    pub unpacked_bytes: u64,
    pub downloads: usize,
    pub optional_files: usize,
    pub worlds: usize,
    #[serde(default)]
    pub warnings: Vec<String>,
}
#[derive(Serialize, Deserialize, Clone)]
#[serde(rename_all = "camelCase")]
pub struct ImportOptions {
    pub name: String,
    pub version_id: String,
    pub loader: String,
    pub loader_version: Option<String>,
    pub include_optional: bool,
}
#[derive(Debug)]
struct Plan {
    info: PackInfo,
    manifest: Value,
    prefix: String,
    raw_prefix: String,
}

pub(crate) fn safe_path(raw: &str) -> Result<String, String> {
    if raw.is_empty() || raw.len() > 1024 || raw.starts_with(['/', '\\']) || raw.contains('\\') {
        return Err(format!("Ruta no válida en el paquete: {raw}"));
    }
    let s = raw.trim_end_matches('/');
    for part in s.split('/') {
        let stem = part.split('.').next().unwrap_or("").to_ascii_uppercase();
        if part.is_empty()
            || part == "."
            || part == ".."
            || part.ends_with(['.', ' '])
            || part
                .chars()
                .any(|c| c.is_control() || "<>:\"|?*".contains(c))
            || ["CON", "PRN", "AUX", "NUL"].contains(&stem.as_str())
            || (stem.len() == 4
                && (stem.starts_with("COM") || stem.starts_with("LPT"))
                && matches!(stem.as_bytes()[3], b'1'..=b'9'))
        {
            return Err(format!("Ruta no segura en el paquete: {raw}"));
        }
    }
    Ok(s.into())
}
fn excluded(path: &str) -> bool {
    let lower = path.to_ascii_lowercase();
    let parts: Vec<_> = lower.split('/').collect();
    let root = parts[0];
    let leaf = parts.last().copied().unwrap_or("");
    [
        "logs",
        "crash-reports",
        "cache",
        "caches",
        "natives",
        "libraries",
        "assets",
        "versions",
    ]
    .contains(&root)
        || parts.iter().any(|s| *s == ".git" || *s == ".ssh")
        || leaf == "session.lock"
        || leaf.starts_with(".env")
        || [
            "accounts.json",
            "launcher_accounts.json",
            "launcher_profiles.json",
            "launcher_profiles_microsoft_store.json",
            "usercache.json",
            "usernamecache.json",
            "local-skin.json",
            "social-session.json",
        ]
        .contains(&leaf)
}
pub(crate) fn safe_file_name(raw: &str) -> Result<String, String> {
    let name = safe_path(raw)?;
    if name != raw || name.contains('/') {
        return Err(format!("Nombre de archivo no válido: {raw}"));
    }
    Ok(name)
}
pub(crate) fn token(s: &str) -> bool {
    !s.is_empty()
        && s.len() <= 100
        && s != "."
        && s != ".."
        && !s.ends_with('.')
        && s.bytes()
            .all(|b| b.is_ascii_alphanumeric() || b"._+-".contains(&b))
}
fn validate_options(o: &ImportOptions) -> Result<(), String> {
    if o.name.trim().is_empty() || o.name.chars().count() > 100 {
        return Err("El nombre debe tener entre 1 y 100 caracteres.".into());
    }
    if !token(&o.version_id) {
        return Err("Indica una versión válida de Minecraft.".into());
    }
    if !["vanilla", "fabric", "forge", "neoforge"].contains(&o.loader.as_str()) {
        return Err(format!(
            "El cargador {} todavía no está soportado.",
            o.loader
        ));
    }
    if o.loader != "vanilla" && !o.loader_version.as_deref().is_some_and(token) {
        return Err("Indica la versión exacta del cargador de mods.".into());
    }
    Ok(())
}
fn json_entry(zip: &mut ZipArchive<File>, name: &str) -> Result<Value, String> {
    let file = zip.by_name(name).map_err(err)?;
    if file.size() > MAX_JSON {
        return Err("Manifiesto demasiado grande.".into());
    }
    let mut bytes = Vec::new();
    file.take(MAX_JSON + 1)
        .read_to_end(&mut bytes)
        .map_err(err)?;
    serde_json::from_slice(&bytes).map_err(|e| format!("Manifiesto no válido: {e}"))
}
fn inspect(path: &Path) -> Result<Plan, String> {
    let mut zip = ZipArchive::new(File::open(path).map_err(err)?)
        .map_err(|e| format!("No es un ZIP/MRPACK válido: {e}"))?;
    if zip.len() > MAX_FILES {
        return Err("El paquete supera 100.000 entradas.".into());
    }
    let mut names = Vec::new();
    let mut seen = HashSet::new();
    let mut total = 0u64;
    let mut worlds = HashSet::new();
    for n in 0..zip.len() {
        let f = zip.by_index(n).map_err(err)?;
        let name = safe_path(f.name())?;
        if !seen.insert(name.to_lowercase()) {
            return Err(format!("Ruta duplicada en el ZIP: {name}"));
        }
        if f.unix_mode().is_some_and(|m| m & 0o170000 == 0o120000) {
            return Err("No se importan enlaces simbólicos.".into());
        }
        if f.size() > MAX_FILE {
            return Err(format!("Archivo demasiado grande: {name}"));
        }
        total = total
            .checked_add(f.size())
            .ok_or("Tamaño de paquete inválido")?;
        if total > MAX_TOTAL {
            return Err("El paquete supera 64 GB descomprimidos.".into());
        }
        if !f.is_dir() {
            if let Some((_, world)) = name.split_once("saves/") {
                worlds.insert(world.split('/').next().unwrap_or("").to_string());
            }
            names.push(name);
        }
    }
    let mut info = PackInfo {
        format: "zip".into(),
        name: path
            .file_stem()
            .unwrap_or_default()
            .to_string_lossy()
            .into(),
        version_id: String::new(),
        loader: "vanilla".into(),
        loader_version: None,
        file_count: names.len(),
        unpacked_bytes: total,
        downloads: 0,
        optional_files: 0,
        worlds: worlds.len(),
        warnings: vec![],
    };
    let manifests: Vec<_> = names
        .iter()
        .filter(|n| {
            [
                "modrinth.index.json",
                "manifest.json",
                "nightverix-instance.json",
            ]
            .contains(&n.rsplit('/').next().unwrap_or(""))
        })
        .cloned()
        .collect();
    let manifest_path = manifests.iter().min_by_key(|n| n.matches('/').count());
    let mut prefix = String::new();
    let mut manifest = json!({});
    let mut raw_prefix = String::new();
    if let Some(m) = manifest_path {
        manifest = json_entry(&mut zip, m)?;
        prefix = m
            .rsplit_once('/')
            .map(|(p, _)| format!("{p}/"))
            .unwrap_or_default();
        let file = m.rsplit('/').next().unwrap_or("");
        if file == "modrinth.index.json" {
            if manifest["formatVersion"] != 1 || manifest["game"] != "minecraft" {
                return Err("Formato de Modrinth no soportado.".into());
            }
            info.format = "modrinth".into();
            info.version_id = manifest["dependencies"]["minecraft"]
                .as_str()
                .unwrap_or("")
                .into();
            let deps = manifest["dependencies"]
                .as_object()
                .ok_or("Faltan las dependencias del modpack")?;
            let mut loaders = 0;
            for (key, value) in deps {
                if key != "minecraft" {
                    loaders += 1;
                    info.loader = key.trim_end_matches("-loader").into();
                    info.loader_version = value.as_str().map(str::to_string);
                }
            }
            if loaders > 1 {
                return Err("El paquete declara varios cargadores incompatibles.".into());
            }
            let files = manifest["files"]
                .as_array()
                .ok_or("Falta files en el manifiesto")?;
            info.downloads = files
                .iter()
                .filter(|f| f["env"]["client"] != "unsupported")
                .count();
            info.optional_files = files
                .iter()
                .filter(|f| f["env"]["client"] == "optional")
                .count();
            if files.len() > 10_000 {
                return Err("Demasiadas descargas en el manifiesto.".into());
            }
            let mut destinations = HashSet::new();
            for f in files {
                let rel = safe_path(f["path"].as_str().ok_or("Falta path")?)?;
                if !destinations.insert(rel.to_lowercase()) {
                    return Err("Destinos duplicados en el manifiesto".into());
                }
            }
        } else if file == "manifest.json" && manifest["manifestType"] == "minecraftModpack" {
            if manifest["manifestVersion"] != 1 {
                return Err("Versión de manifiesto CurseForge no soportada".into());
            }
            info.format = "curseforge".into();
            info.version_id = manifest["minecraft"]["version"]
                .as_str()
                .unwrap_or("")
                .into();
            if let Some(loaders) = manifest["minecraft"]["modLoaders"].as_array() {
                if loaders.len() > 1 {
                    return Err("El paquete declara más de un cargador.".into());
                }
                if let Some(loader) = loaders.first() {
                    let id = loader["id"].as_str().ok_or("Cargador no válido")?;
                    let (kind, ver) = id.split_once('-').ok_or("Versión de cargador no válida")?;
                    info.loader = kind.to_lowercase();
                    info.loader_version = Some(ver.into());
                }
            }
            let files = manifest["files"]
                .as_array()
                .ok_or("Falta files en el manifiesto")?;
            if files.len() > 10_000 {
                return Err("Demasiados archivos CurseForge.".into());
            }
            info.downloads = files.len();
            info.optional_files = files.iter().filter(|f| f["required"] == false).count();
            safe_path(manifest["overrides"].as_str().unwrap_or("overrides"))?;
        } else if file == "nightverix-instance.json" {
            if manifest["formatVersion"] != 1 {
                return Err("Versión de copia Nightverix no soportada.".into());
            }
            info.version_id = manifest["versionId"].as_str().unwrap_or("").into();
            info.loader = manifest["loader"].as_str().unwrap_or("vanilla").into();
            info.loader_version = manifest["loaderVersion"].as_str().map(str::to_string);
            raw_prefix = format!("{prefix}instance/");
        } else {
            manifest = json!({});
            prefix.clear();
        }
        if let Some(name) = manifest["name"].as_str() {
            info.name = name.into();
        }
    }
    if manifest.as_object().is_some_and(|o| o.is_empty()) {
        if let Some(n) = names
            .iter()
            .find(|n| n.starts_with(".minecraft/") || n.contains("/.minecraft/"))
        {
            let end = n.find(".minecraft/").unwrap() + 11;
            raw_prefix = n[..end].into();
        } else if let Some(first) = names
            .first()
            .and_then(|n| n.split_once('/').map(|(p, _)| p))
        {
            if ![
                "mods",
                "config",
                "saves",
                "resourcepacks",
                "shaderpacks",
                "screenshots",
                "kubejs",
                "scripts",
                "defaultconfigs",
            ]
            .contains(&first)
                && names.iter().all(|n| n.starts_with(&format!("{first}/")))
            {
                raw_prefix = format!("{first}/");
            }
        }
        info.warnings.push(
            "Este ZIP no declara Minecraft ni cargador. Indica sus versiones antes de importar."
                .into(),
        );
    } else {
        let mut validation = ImportOptions {
            name: info.name.clone(),
            version_id: info.version_id.clone(),
            loader: info.loader.clone(),
            loader_version: info.loader_version.clone(),
            include_optional: true,
        };
        if info.format == "zip" && info.loader != "vanilla" && info.loader_version.is_none() {
            info.warnings.push("Esta instancia antigua no guardaba la versión del cargador. Indica su versión exacta para restaurarla.".into());
            validation.loader_version = Some("unknown".into());
        }
        validate_options(&validation)?;
    }
    info.warnings.push("Se creará una instancia nueva. Después pulsa Descargar para preparar Minecraft, Java y el cargador; los mundos se conservan.".into());
    Ok(Plan {
        info,
        manifest,
        prefix,
        raw_prefix,
    })
}
#[tauri::command]
pub async fn inspect_instance_pack(path: String) -> Result<PackInfo, String> {
    tokio::task::spawn_blocking(move || inspect(Path::new(&path)).map(|p| p.info))
        .await
        .map_err(err)?
}

fn extract(path: &Path, stage: &Path, plan: &Plan) -> Result<(), String> {
    let mut zip = ZipArchive::new(File::open(path).map_err(err)?).map_err(err)?;
    let roots = match plan.info.format.as_str() {
        "modrinth" => vec![
            format!("{}overrides/", plan.prefix),
            format!("{}client-overrides/", plan.prefix),
        ],
        "curseforge" => vec![format!(
            "{}{}/",
            plan.prefix,
            plan.manifest["overrides"]
                .as_str()
                .unwrap_or("overrides")
                .trim_end_matches('/')
        )],
        _ => vec![plan.raw_prefix.clone()],
    };
    if zip.len() > MAX_FILES {
        return Err("Demasiados archivos en el paquete.".into());
    }
    let mut total = 0;
    for root in roots {
        for i in 0..zip.len() {
            let mut file = zip.by_index(i).map_err(err)?;
            if file.is_dir() {
                continue;
            }
            let Some(rel) = file.name().strip_prefix(&root) else {
                continue;
            };
            if rel == "nightverix-instance.json" || rel.is_empty() || excluded(rel) {
                continue;
            }
            let rel = safe_path(rel)?;
            let dest = stage.join(&rel);
            if let Some(p) = dest.parent() {
                fs::create_dir_all(p).map_err(err)?;
            }
            let mut out = File::create(&dest).map_err(err)?;
            let expected = file.size();
            let count =
                std::io::copy(&mut (&mut file).take(MAX_FILE + 1), &mut out).map_err(err)?;
            if count != expected || count > MAX_FILE {
                return Err("Contenido ZIP con tamaño incorrecto.".into());
            }
            total += count;
            if total > MAX_TOTAL {
                return Err("Paquete demasiado grande.".into());
            }
        }
    }
    Ok(())
}
pub(crate) fn allowed_url(url: &str) -> bool {
    reqwest::Url::parse(url).is_ok_and(|u| {
        u.scheme() == "https"
            && u.port_or_known_default() == Some(443)
            && u.username().is_empty()
            && u.password().is_none()
            && u.host_str().is_some_and(|h| {
                [
                    "cdn.modrinth.com",
                    "edge.forgecdn.net",
                    "mediafilez.forgecdn.net",
                    "media.forgecdn.net",
                    "github.com",
                    "raw.githubusercontent.com",
                    "objects.githubusercontent.com",
                    "release-assets.githubusercontent.com",
                    "gitlab.com",
                ]
                .contains(&h)
            })
    })
}
pub(crate) fn public_client() -> Result<reqwest::Client, String> {
    reqwest::Client::builder()
        .user_agent("NightverixClient/0.1.4 packs")
        .timeout(std::time::Duration::from_secs(180))
        .redirect(reqwest::redirect::Policy::custom(|a| {
            if a.previous().len() > 8 || !allowed_url(a.url().as_str()) {
                a.error("Redirección de descarga no permitida")
            } else {
                a.follow()
            }
        }))
        .build()
        .map_err(err)
}
pub(crate) fn valid_hash(value: &str, len: usize) -> bool {
    value.len() == len && value.bytes().all(|b| b.is_ascii_hexdigit())
}
async fn download(
    client: &reqwest::Client,
    url: &str,
    dest: &Path,
    sha1: &str,
    sha512: Option<&str>,
    size: u64,
) -> Result<(), String> {
    if !allowed_url(url) {
        return Err(format!(
            "El paquete solicita una descarga de un origen no admitido: {url}"
        ));
    }
    if !valid_hash(sha1, 40) || sha512.is_some_and(|s| !valid_hash(s, 128)) || size > MAX_FILE {
        return Err("Tamaño o hash de descarga no válido.".into());
    }
    if let Some(parent) = dest.parent() {
        fs::create_dir_all(parent).map_err(err)?;
    }
    let mut response = client
        .get(url)
        .send()
        .await
        .map_err(err)?
        .error_for_status()
        .map_err(err)?;
    let mut file = File::create(dest).map_err(err)?;
    let mut h1 = Sha1::new();
    let mut h512 = Sha512::new();
    let mut count = 0u64;
    while let Some(chunk) = response.chunk().await.map_err(err)? {
        count += chunk.len() as u64;
        if count > size || count > MAX_FILE {
            return Err("La descarga supera el tamaño indicado.".into());
        }
        h1.update(&chunk);
        h512.update(&chunk);
        file.write_all(&chunk).map_err(err)?;
    }
    if count != size
        || hex::encode(h1.finalize()) != sha1.to_lowercase()
        || sha512.is_some_and(|s| hex::encode(h512.finalize()) != s.to_lowercase())
    {
        return Err(format!(
            "Falló la integridad de {}",
            dest.file_name().unwrap_or_default().to_string_lossy()
        ));
    }
    Ok(())
}
struct Staging(PathBuf);
impl Drop for Staging {
    fn drop(&mut self) {
        let _ = fs::remove_dir_all(&self.0);
    }
}

#[tauri::command]
pub async fn import_instance_pack(
    app: AppHandle,
    path: String,
    options: ImportOptions,
) -> Result<Instance, String> {
    import_pack(Some(app), path, options).await
}
async fn import_pack(
    app: Option<AppHandle>,
    path: String,
    options: ImportOptions,
) -> Result<Instance, String> {
    let _busy = Busy::new("__import__")?;
    validate_options(&options)?;
    let source = PathBuf::from(path);
    let p = source.clone();
    let plan = tokio::task::spawn_blocking(move || inspect(&p))
        .await
        .map_err(err)??;
    if !plan.info.version_id.is_empty()
        && (options.version_id != plan.info.version_id
            || options.loader != plan.info.loader
            || (plan.info.loader_version.is_some()
                && options.loader_version != plan.info.loader_version))
    {
        return Err("No cambies las versiones declaradas por el modpack.".into());
    }
    let id = uuid::Uuid::new_v4().to_string();
    let stage = storage::instances_dir().join(format!(".import-{id}"));
    fs::create_dir(&stage).map_err(err)?;
    let cleanup = Staging(stage.clone());
    let client = public_client()?;
    let mut manifest_entries = serde_json::Map::new();
    let mut destinations = HashSet::new();
    let mut download_total = plan.info.unpacked_bytes;
    if plan.info.format == "modrinth" {
        let files = plan.manifest["files"].as_array().ok_or("Falta files")?;
        for (i, f) in files.iter().enumerate() {
            if f["env"]["client"] == "unsupported"
                || (f["env"]["client"] == "optional" && !options.include_optional)
            {
                continue;
            }
            let rel = safe_path(f["path"].as_str().ok_or("Falta path")?)?;
            if excluded(&rel) {
                return Err(format!(
                    "El paquete intenta instalar un archivo reservado: {rel}"
                ));
            }
            let size = f["fileSize"].as_u64().ok_or("Falta fileSize")?;
            download_total = download_total.checked_add(size).ok_or("Tamaño inválido")?;
            if download_total > MAX_TOTAL {
                return Err("El paquete supera 64 GB.".into());
            }
            progress(&app, &format!("Descargando {rel}"), i, files.len());
            let urls = f["downloads"]
                .as_array()
                .ok_or("Faltan enlaces de descarga")?;
            let h1 = f["hashes"]["sha1"].as_str().ok_or("Falta SHA1")?;
            let h512 = f["hashes"]["sha512"].as_str().ok_or("Falta SHA512")?;
            let mut last = Err("No hay enlaces de descarga compatibles.".to_string());
            for url in urls.iter().filter_map(Value::as_str).take(8) {
                last = download(&client, url, &stage.join(&rel), h1, Some(h512), size).await;
                if last.is_ok() {
                    break;
                }
            }
            last?;
        }
    } else if plan.info.format == "curseforge" {
        let files = plan.manifest["files"].as_array().ok_or("Falta files")?;
        for (i, f) in files.iter().enumerate() {
            if f["required"] == false && !options.include_optional {
                continue;
            }
            let project = f["projectID"].as_u64().ok_or("projectID no válido")?;
            let file_id = f["fileID"].as_u64().ok_or("fileID no válido")?;
            progress(
                &app,
                &format!("Descargando CurseForge {project}/{file_id}"),
                i,
                files.len(),
            );
            let data = crate::content::curseforge::pack_api(
                &format!("mods/{project}/files/{file_id}"),
                None,
            )
            .await?;
            let file = &data["data"];
            if file["modId"].as_u64() != Some(project) || file["id"].as_u64() != Some(file_id) {
                return Err("CurseForge devolvió un archivo distinto al solicitado.".into());
            }
            let name = safe_path(file["fileName"].as_str().ok_or("Falta nombre de archivo")?)?;
            if name.contains('/') {
                return Err("Nombre de archivo CurseForge inválido".into());
            }
            let url = file["downloadUrl"].as_str();
            let project_data =
                crate::content::curseforge::pack_api(&format!("mods/{project}"), None).await?;
            let folder = match project_data["data"]["classId"].as_u64() {
                Some(6) => "mods",
                Some(12) => "resourcepacks",
                Some(6552) => "shaderpacks",
                _ => {
                    return Err(format!(
                        "Tipo de contenido CurseForge no soportado: {project}"
                    ))
                }
            };
            let rel = format!("{folder}/{name}");
            if !destinations.insert(rel.to_lowercase()) {
                return Err("CurseForge contiene archivos duplicados.".into());
            }
            let h1 = file["hashes"]
                .as_array()
                .and_then(|hs| hs.iter().find(|h| h["algo"] == 1))
                .and_then(|h| h["value"].as_str())
                .ok_or("CurseForge no proporciona SHA1")?;
            let size = file["fileLength"]
                .as_u64()
                .ok_or("Falta tamaño CurseForge")?;
            download_total = download_total.checked_add(size).ok_or("Tamaño inválido")?;
            if download_total > MAX_TOTAL {
                return Err("El paquete supera 64 GB.".into());
            }
            if let Some(url) = url {
                download(&client, url, &stage.join(&rel), h1, None, size).await?;
            } else {
                let override_name = format!(
                    "{}{}/{}",
                    plan.prefix,
                    plan.manifest["overrides"]
                        .as_str()
                        .unwrap_or("overrides")
                        .trim_end_matches('/'),
                    rel
                );
                let mut zip = ZipArchive::new(File::open(&source).map_err(err)?).map_err(err)?;
                let mut embedded=zip.by_name(&override_name).map_err(|_|format!("CurseForge {project}/{file_id} no permite descarga automática. Incluye el archivo {name} en {override_name} y vuelve a importar; no se ha creado ninguna instancia."))?;
                if embedded.size() != size || size > MAX_FILE {
                    return Err("La copia incluida no coincide con el tamaño de CurseForge.".into());
                }
                let dest = stage.join(&rel);
                fs::create_dir_all(dest.parent().unwrap()).map_err(err)?;
                std::io::copy(
                    &mut (&mut embedded).take(size + 1),
                    &mut File::create(&dest).map_err(err)?,
                )
                .map_err(err)?;
                if hashes(&dest)?.0 != h1.to_lowercase() {
                    return Err("La copia incluida no coincide con el hash de CurseForge.".into());
                }
            }
            if folder == "mods" {
                manifest_entries.insert(
                    name,
                    json!({"projectId":project.to_string(),"source":"curseforge"}),
                );
            }
        }
    }
    progress(&app, "Extrayendo ajustes y mundos…", 0, 0);
    let target = stage.clone();
    tokio::task::spawn_blocking(move || extract(&source, &target, &plan))
        .await
        .map_err(err)??;
    if !manifest_entries.is_empty() && !stage.join("mods-manifest.json").exists() {
        fs::write(
            stage.join("mods-manifest.json"),
            serde_json::to_vec(&json!({"entries":manifest_entries})).map_err(err)?,
        )
        .map_err(err)?;
    }
    let final_dir = storage::instances_dir().join(&id);
    fs::rename(&stage, &final_dir).map_err(err)?;
    let instance = Instance {
        id: id.clone(),
        name: options.name.trim().into(),
        version_id: options.version_id,
        loader: options.loader.clone(),
        loader_version: if options.loader == "vanilla" {
            None
        } else {
            options.loader_version
        },
        created_at: std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .map_err(err)?
            .as_secs() as i64,
        installed: false,
    };
    if let Err(e) = instances::register_import(instance.clone()) {
        let _ = fs::remove_dir_all(final_dir);
        return Err(e);
    }
    drop(cleanup);
    progress(
        &app,
        "Instancia importada. Prepara Minecraft con Descargar.",
        1,
        1,
    );
    if let Some(app) = app {
        let _ = app.emit("instances-changed", ());
    }
    Ok(instance)
}

struct SourceFile {
    rel: String,
    path: PathBuf,
    size: u64,
    modified: std::time::SystemTime,
}
fn collect(
    root: &Path,
    current: &Path,
    files: &mut Vec<SourceFile>,
    total: &mut u64,
    worlds: bool,
) -> Result<(), String> {
    for e in fs::read_dir(current).map_err(err)? {
        let e = e.map_err(err)?;
        let path = e.path();
        let rel = path
            .strip_prefix(root)
            .map_err(err)?
            .to_string_lossy()
            .replace('\\', "/");
        if excluded(&rel) || (!worlds && (rel == "saves" || rel.starts_with("saves/"))) {
            continue;
        }
        safe_path(&rel)?;
        let m = fs::symlink_metadata(&path).map_err(err)?;
        if m.file_type().is_symlink() {
            return Err(format!("No se exportan enlaces: {rel}"));
        }
        #[cfg(windows)]
        {
            use std::os::windows::fs::MetadataExt;
            if m.file_attributes() & 0x400 != 0 {
                return Err(format!("No se exportan enlaces de Windows: {rel}"));
            }
        }
        if m.is_dir() {
            collect(root, &path, files, total, worlds)?;
        } else if m.is_file() {
            *total = total.checked_add(m.len()).ok_or("Tamaño inválido")?;
            if *total > MAX_TOTAL || m.len() > MAX_FILE || files.len() >= MAX_FILES {
                return Err(
                    "La instancia supera los límites de exportación (64 GB / 100.000 archivos)."
                        .into(),
                );
            }
            files.push(SourceFile {
                rel,
                path,
                size: m.len(),
                modified: m.modified().map_err(err)?,
            });
        }
    }
    Ok(())
}
fn hashes(path: &Path) -> Result<(String, String), String> {
    let mut f = File::open(path).map_err(err)?;
    let mut h1 = Sha1::new();
    let mut h512 = Sha512::new();
    let mut buffer = [0u8; 65536];
    loop {
        let n = f.read(&mut buffer).map_err(err)?;
        if n == 0 {
            break;
        }
        h1.update(&buffer[..n]);
        h512.update(&buffer[..n]);
    }
    Ok((hex::encode(h1.finalize()), hex::encode(h512.finalize())))
}
fn fingerprint(path: &Path) -> Result<u32, String> {
    let bytes = fs::read(path).map_err(err)?;
    let bytes: Vec<_> = bytes
        .into_iter()
        .filter(|b| ![9, 10, 13, 32].contains(b))
        .collect();
    let m = 0x5bd1e995u32;
    let mut h = 1u32 ^ (bytes.len() as u32);
    let mut chunks = bytes.chunks_exact(4);
    for chunk in &mut chunks {
        let mut k = u32::from_le_bytes(chunk.try_into().unwrap());
        k = k.wrapping_mul(m);
        k ^= k >> 24;
        k = k.wrapping_mul(m);
        h = h.wrapping_mul(m) ^ k;
    }
    let tail = chunks.remainder();
    if tail.len() == 3 {
        h ^= (tail[2] as u32) << 16;
    }
    if tail.len() >= 2 {
        h ^= (tail[1] as u32) << 8;
    }
    if !tail.is_empty() {
        h ^= tail[0] as u32;
        h = h.wrapping_mul(m);
    }
    h ^= h >> 13;
    h = h.wrapping_mul(m);
    h ^= h >> 15;
    Ok(h)
}
fn is_content(rel: &str) -> bool {
    ["mods/", "resourcepacks/", "shaderpacks/"]
        .iter()
        .any(|p| rel.starts_with(p))
        && (rel.ends_with(".jar") || rel.ends_with(".zip"))
}

fn write_pack(
    dest: &Path,
    files: &[SourceFile],
    format: &str,
    manifest: &Value,
    references: &HashSet<String>,
) -> Result<(), String> {
    if dest.exists() {
        return Err(
            "Ya existe ese archivo. Elige otro nombre para conservar la copia anterior.".into(),
        );
    }
    let parent = dest.parent().ok_or("Destino inválido")?;
    let temporary = parent.join(format!(".nightverix-export-{}.tmp", uuid::Uuid::new_v4()));
    let result = (|| {
        let mut zip = ZipWriter::new(
            File::options()
                .write(true)
                .create_new(true)
                .open(&temporary)
                .map_err(err)?,
        );
        let opts = SimpleFileOptions::default()
            .compression_method(zip::CompressionMethod::Deflated)
            .large_file(true);
        let manifest_name = match format {
            "modrinth" => "modrinth.index.json",
            "curseforge" => "manifest.json",
            _ => "nightverix-instance.json",
        };
        zip.start_file(manifest_name, opts).map_err(err)?;
        zip.write_all(&serde_json::to_vec_pretty(manifest).map_err(err)?)
            .map_err(err)?;
        for f in files {
            let now = fs::metadata(&f.path).map_err(err)?;
            if now.len() != f.size || now.modified().map_err(err)? != f.modified {
                return Err(format!(
                    "{} cambió durante la exportación. Cierra el juego e inténtalo otra vez.",
                    f.rel
                ));
            }
            if references.contains(&f.rel) {
                continue;
            }
            zip.start_file(
                format!(
                    "{}/{}",
                    if format == "zip" {
                        "instance"
                    } else {
                        "overrides"
                    },
                    f.rel
                ),
                opts,
            )
            .map_err(err)?;
            let copied =
                std::io::copy(&mut File::open(&f.path).map_err(err)?, &mut zip).map_err(err)?;
            if copied != f.size
                || fs::metadata(&f.path)
                    .map_err(err)?
                    .modified()
                    .map_err(err)?
                    != f.modified
            {
                return Err("Un archivo cambió durante la copia.".into());
            }
        }
        zip.finish().map_err(err)?.sync_all().map_err(err)?;
        let mut out = File::options()
            .write(true)
            .create_new(true)
            .open(dest)
            .map_err(err)?;
        let copy = std::io::copy(&mut File::open(&temporary).map_err(err)?, &mut out)
            .and_then(|_| out.sync_all());
        drop(out);
        if let Err(e) = copy {
            let _ = fs::remove_file(dest);
            return Err(err(e));
        }
        Ok(())
    })();
    let _ = fs::remove_file(temporary);
    result
}

#[tauri::command]
pub async fn export_instance_pack(
    app: AppHandle,
    instance_id: String,
    path: String,
    format: String,
    include_worlds: bool,
) -> Result<(), String> {
    export_pack(Some(app), instance_id, path, format, include_worlds).await
}
async fn export_pack(
    app: Option<AppHandle>,
    instance_id: String,
    path: String,
    format: String,
    include_worlds: bool,
) -> Result<(), String> {
    if !["zip", "modrinth", "curseforge"].contains(&format.as_str()) {
        return Err("Formato no válido.".into());
    }
    let _busy = Busy::new(&instance_id)?;
    let instance = instances::get_instance(&instance_id)?;
    if crate::game::process::list_running_instances()
        .iter()
        .any(|i| i.instance_id == instance_id)
    {
        return Err("Cierra Minecraft antes de exportar sus mundos.".into());
    }
    let root = instances::instance_game_dir(&instance_id);
    let target = PathBuf::from(&path);
    if !target.is_absolute() {
        return Err("Elige una ruta absoluta para la exportación.".into());
    }
    let target_parent = target
        .parent()
        .ok_or("Destino inválido")?
        .canonicalize()
        .map_err(err)?;
    if target_parent.starts_with(root.canonicalize().map_err(err)?) {
        return Err("Guarda la copia fuera de la carpeta de esta instancia.".into());
    }
    if target.exists() {
        return Err("Ese archivo ya existe. Elige otro nombre.".into());
    }
    progress(&app, "Revisando archivos y mundos…", 0, 0);
    let root_copy = root.clone();
    let files = tokio::task::spawn_blocking(move || {
        let mut files = vec![];
        collect(&root_copy, &root_copy, &mut files, &mut 0, include_worlds)?;
        Ok::<_, String>(files)
    })
    .await
    .map_err(err)??;
    let mut refs = HashSet::new();
    let mut indexed = Vec::new();
    let mut cf_files = Vec::new();
    let mut candidates = Vec::new();
    if format != "zip" {
        for (i, f) in files.iter().enumerate().filter(|(_, f)| is_content(&f.rel)) {
            if f.size > 512 * 1024 * 1024 {
                return Err(format!(
                    "{} supera 512 MB; usa ZIP para una copia completa.",
                    f.rel
                ));
            }
            progress(&app, &format!("Identificando {}", f.rel), i, files.len());
            let path = f.path.clone();
            let cf = format == "curseforge";
            let (h1, h512, fp) = tokio::task::spawn_blocking(move || {
                let (h1, h512) = hashes(&path)?;
                Ok::<_, String>((h1, h512, if cf { fingerprint(&path)? } else { 0 }))
            })
            .await
            .map_err(err)??;
            candidates.push((f, h1, h512, fp));
        }
    }
    if format == "modrinth" {
        let client = public_client()?;
        for chunk in candidates.chunks(100) {
            let response:Value=client.post("https://api.modrinth.com/v2/version_files").json(&json!({"hashes":chunk.iter().map(|c|&c.1).collect::<Vec<_>>(),"algorithm":"sha1"})).send().await.map_err(err)?.error_for_status().map_err(err)?.json().await.map_err(err)?;
            for (f, h1, h512, _) in chunk {
                if let Some(found) = response[h1]
                    .get("files")
                    .and_then(Value::as_array)
                    .and_then(|fs| {
                        fs.iter()
                            .find(|v| v["hashes"]["sha1"].as_str() == Some(h1.as_str()))
                    })
                {
                    if let Some(url) = found["url"].as_str().filter(|u| allowed_url(u)) {
                        indexed.push(json!({"path":f.rel,"hashes":{"sha1":h1,"sha512":h512},"downloads":[url],"fileSize":f.size}));
                        refs.insert(f.rel.clone());
                    }
                }
            }
        }
    } else if format == "curseforge" {
        for chunk in candidates.chunks(100) {
            let response = crate::content::curseforge::pack_api(
                "fingerprints",
                Some(json!({"fingerprints":chunk.iter().map(|c|c.3).collect::<Vec<_>>()})),
            )
            .await?;
            let matches = response["data"]["exactMatches"]
                .as_array()
                .ok_or("Respuesta de fingerprints inválida")?;
            for (f, h1, _, _) in chunk {
                if let Some(found) = matches.iter().map(|m| &m["file"]).find(|file| {
                    file["hashes"].as_array().is_some_and(|hs| {
                        hs.iter()
                            .any(|h| h["algo"] == 1 && h["value"].as_str() == Some(h1.as_str()))
                    })
                }) {
                    if found["fileName"].as_str() == f.path.file_name().and_then(|s| s.to_str())
                        && found["downloadUrl"].as_str().is_some()
                    {
                        cf_files.push(json!({"projectID":found["modId"],"fileID":found["id"],"required":true}));
                        refs.insert(f.rel.clone());
                    }
                }
            }
        }
    }
    let manifest = match format.as_str() {
        "modrinth" => {
            let mut deps = json!({"minecraft":instance.version_id});
            if instance.loader != "vanilla" {
                let key = if instance.loader == "fabric" {
                    "fabric-loader"
                } else {
                    &instance.loader
                };
                deps[key] = json!(instance
                    .loader_version
                    .as_ref()
                    .ok_or("Falta la versión exacta del cargador")?);
            }
            json!({"formatVersion":1,"game":"minecraft","versionId":"1.0.0","name":instance.name,"files":indexed,"dependencies":deps})
        }
        "curseforge" => {
            let loaders = if instance.loader == "vanilla" {
                vec![]
            } else {
                vec![
                    json!({"id":format!("{}-{}",instance.loader,instance.loader_version.as_ref().ok_or("Falta la versión exacta del cargador")?),"primary":true}),
                ]
            };
            json!({"manifestType":"minecraftModpack","manifestVersion":1,"name":instance.name,"version":"1.0.0","author":"Nightverix","minecraft":{"version":instance.version_id,"modLoaders":loaders},"files":cf_files,"overrides":"overrides"})
        }
        _ => {
            json!({"formatVersion":1,"name":instance.name,"versionId":instance.version_id,"loader":instance.loader,"loaderVersion":instance.loader_version})
        }
    };
    progress(&app, "Comprimiendo la instancia y sus mundos…", 0, 0);
    tokio::task::spawn_blocking(move || write_pack(&target, &files, &format, &manifest, &refs))
        .await
        .map_err(err)??;
    progress(&app, "Exportación completada", 1, 1);
    Ok(())
}
#[cfg(test)]
mod tests {
    use super::*;
    struct TestDir(PathBuf);
    impl TestDir {
        fn new() -> Self {
            let p = std::env::temp_dir().join(format!("nv-packs-test-{}", uuid::Uuid::new_v4()));
            fs::create_dir(&p).unwrap();
            Self(p)
        }
        fn join(&self, p: &str) -> PathBuf {
            self.0.join(p)
        }
    }
    impl Drop for TestDir {
        fn drop(&mut self) {
            let _ = fs::remove_dir_all(&self.0);
        }
    }
    fn make_zip(path: &Path, entries: &[(&str, &[u8])]) {
        let mut z = ZipWriter::new(File::create(path).unwrap());
        for (name, bytes) in entries {
            z.start_file(
                *name,
                SimpleFileOptions::default().compression_method(zip::CompressionMethod::Deflated),
            )
            .unwrap();
            z.write_all(bytes).unwrap();
        }
        z.finish().unwrap();
    }
    fn write(root: &Path, rel: &str, bytes: &[u8]) {
        let p = root.join(rel);
        fs::create_dir_all(p.parent().unwrap()).unwrap();
        fs::write(p, bytes).unwrap();
    }
    fn opts() -> ImportOptions {
        ImportOptions {
            name: "Copia".into(),
            version_id: "1.21.1".into(),
            loader: "vanilla".into(),
            loader_version: None,
            include_optional: true,
        }
    }

    #[test]
    fn legacy_zip_can_request_missing_loader_version() {
        let d = TestDir::new();
        let m=serde_json::to_vec(&json!({"formatVersion":1,"name":"Legacy","versionId":"1.21.1","loader":"fabric","loaderVersion":null})).unwrap();
        make_zip(
            &d.join("legacy.zip"),
            &[
                ("nightverix-instance.json", &m),
                ("instance/saves/world/level.dat", b"world"),
            ],
        );
        let p = inspect(&d.join("legacy.zip")).unwrap();
        assert_eq!(p.info.loader, "fabric");
        assert!(p.info.loader_version.is_none());
    }
    #[test]
    fn world_names_do_not_trigger_cache_exclusions() {
        for path in [
            "saves/logs/level.dat",
            "saves/assets/region/r.0.0.mca",
            "config/mod/cache/settings.json",
        ] {
            assert!(!excluded(path));
        }
        for path in [
            "logs/latest.log",
            "assets/index.json",
            "saves/world/session.lock",
            "accounts.json",
        ] {
            assert!(excluded(path));
        }
    }
    #[test]
    fn windows_paths_and_untrusted_urls_are_rejected() {
        for path in [
            "../outside",
            "mods/../../outside",
            "C:/outside",
            "/outside",
            "mods\\bad.jar",
            "mods/x.jar:stream",
            "config/CON.json",
            "LPT1/a",
            "mods/trailing.",
            "mods/trailing ",
            "mods//x",
        ] {
            assert!(safe_path(path).is_err(), "{path}");
        }
        assert_eq!(
            safe_path("saves/Mi mundo/region/r.0.0.mca").unwrap(),
            "saves/Mi mundo/region/r.0.0.mca"
        );
        for url in [
            "http://cdn.modrinth.com/x",
            "https://127.0.0.1/a",
            "https://cdn.modrinth.com.evil.test/x",
            "https://user:password@cdn.modrinth.com/x",
            "https://cdn.modrinth.com:123/x",
            "file:///C:/secret",
        ] {
            assert!(!allowed_url(url));
        }
        assert!(allowed_url(
            "https://cdn.modrinth.com/data/a/versions/b/mod.jar"
        ));
    }
    #[test]
    fn zip_rejects_case_collisions_traversal_and_symlinks() {
        let d = TestDir::new();
        for entries in [
            vec![
                ("mods/X.jar", b"a".as_slice()),
                ("mods/x.jar", b"b".as_slice()),
            ],
            vec![("../escape", b"a".as_slice())],
        ] {
            make_zip(&d.join("bad.zip"), &entries);
            assert!(inspect(&d.join("bad.zip")).is_err());
        }
        let mut z = ZipWriter::new(File::create(d.join("link.zip")).unwrap());
        z.add_symlink("mods/link", "../../outside", SimpleFileOptions::default())
            .unwrap();
        z.finish().unwrap();
        assert!(inspect(&d.join("link.zip")).is_err());
    }
    #[test]
    fn roundtrip_all_three_formats_keeps_worlds_and_configs() {
        let d = TestDir::new();
        let root = d.join("original");
        fs::create_dir(&root).unwrap();
        write(&root, "mods/example.jar", b"mod fixture");
        write(&root, "config/example.json", b"{\"volume\":42}");
        write(&root, "saves/Mundo con espacios/level.dat", b"NBT fixture");
        write(
            &root,
            "saves/Mundo con espacios/region/r.0.0.mca",
            b"region fixture",
        );
        write(&root, "options.txt", b"music:0.5");
        write(&root, "accounts.json", b"must not export");
        write(&root, "logs/latest.log", b"must not export");
        let mut files = vec![];
        collect(&root, &root, &mut files, &mut 0, true).unwrap();
        assert_eq!(files.len(), 5);
        for format in ["zip", "modrinth", "curseforge"] {
            let manifest = match format {
                "modrinth" => {
                    json!({"formatVersion":1,"game":"minecraft","versionId":"1.0.0","name":"Prueba","dependencies":{"minecraft":"1.21.1"},"files":[]})
                }
                "curseforge" => {
                    json!({"manifestType":"minecraftModpack","manifestVersion":1,"name":"Prueba","version":"1.0.0","minecraft":{"version":"1.21.1","modLoaders":[]},"files":[],"overrides":"overrides"})
                }
                _ => {
                    json!({"formatVersion":1,"name":"Prueba","versionId":"1.21.1","loader":"vanilla","loaderVersion":null})
                }
            };
            let target = d.join(&format!("{format}.zip"));
            write_pack(&target, &files, format, &manifest, &HashSet::new()).unwrap();
            let plan = inspect(&target).unwrap();
            assert_eq!(plan.info.version_id, "1.21.1");
            assert_eq!(plan.info.worlds, 1);
            let restored = d.join(&format!("restored-{format}"));
            fs::create_dir(&restored).unwrap();
            extract(&target, &restored, &plan).unwrap();
            for f in &files {
                assert_eq!(
                    fs::read(restored.join(&f.rel)).unwrap(),
                    fs::read(&f.path).unwrap()
                );
            }
            assert!(!restored.join("accounts.json").exists());
            assert!(!restored.join("logs/latest.log").exists());
            assert!(write_pack(&target, &files, format, &manifest, &HashSet::new()).is_err());
        }
        let mut without = vec![];
        collect(&root, &root, &mut without, &mut 0, false).unwrap();
        assert_eq!(without.len(), 3);
    }
    #[test]
    fn modrinth_client_overrides_win_and_server_overrides_are_ignored() {
        let d = TestDir::new();
        let m=serde_json::to_vec(&json!({"formatVersion":1,"game":"minecraft","name":"Prioridad","dependencies":{"minecraft":"1.21.1","fabric-loader":"0.16.14"},"files":[]})).unwrap();
        make_zip(
            &d.join("pack.mrpack"),
            &[
                ("folder/modrinth.index.json", &m),
                ("folder/overrides/config/test.txt", b"base"),
                ("folder/client-overrides/config/test.txt", b"client"),
                ("folder/server-overrides/secret.txt", b"server"),
            ],
        );
        let p = inspect(&d.join("pack.mrpack")).unwrap();
        assert_eq!(p.info.loader, "fabric");
        let out = d.join("out");
        extract(&d.join("pack.mrpack"), &out, &p).unwrap();
        assert_eq!(fs::read(out.join("config/test.txt")).unwrap(), b"client");
        assert!(!out.join("secret.txt").exists());
    }
    #[test]
    fn raw_minecraft_directory_is_detected_without_guessing_versions() {
        let d = TestDir::new();
        make_zip(
            &d.join("raw.zip"),
            &[
                ("OldProfile/.minecraft/saves/MyWorld/level.dat", b"world"),
                ("OldProfile/instance.cfg", b"not game data"),
            ],
        );
        let p = inspect(&d.join("raw.zip")).unwrap();
        assert_eq!(p.info.version_id, "");
        assert_eq!(p.raw_prefix, "OldProfile/.minecraft/");
        extract(&d.join("raw.zip"), &d.join("out"), &p).unwrap();
        assert!(d.join("out/saves/MyWorld/level.dat").exists());
        assert!(!d.join("out/instance.cfg").exists());
    }
    #[test]
    fn rejects_unsupported_loaders_and_changed_source_files() {
        let d = TestDir::new();
        let m=serde_json::to_vec(&json!({"formatVersion":1,"game":"minecraft","name":"Quilt","dependencies":{"minecraft":"1.21.1","quilt-loader":"0.1"},"files":[]})).unwrap();
        make_zip(&d.join("quilt.zip"), &[("modrinth.index.json", &m)]);
        assert!(inspect(&d.join("quilt.zip")).unwrap_err().contains("quilt"));
        let root = d.join("source");
        write(&root, "options.txt", b"one");
        let mut files = vec![];
        collect(&root, &root, &mut files, &mut 0, true).unwrap();
        write(&root, "options.txt", b"changed content");
        assert!(write_pack(
            &d.join("changed.zip"),
            &files,
            "zip",
            &json!({}),
            &HashSet::new()
        )
        .is_err());
        assert!(!d.join("changed.zip").exists());
    }
    #[tokio::test]
    async fn imports_are_new_instances_and_failed_registration_rolls_back() {
        let d = TestDir::new();
        let _env = storage::test_support::DataRoot::new(&d.join("data"));
        let existing =
            instances::create_instance("Original".into(), "1.21.1".into(), "vanilla".into(), None)
                .unwrap();
        write(
            &instances::instance_game_dir(&existing.id),
            "saves/Original/level.dat",
            b"keep me",
        );
        make_zip(
            &d.join("raw.zip"),
            &[
                ("saves/Imported/level.dat", b"imported world"),
                ("config/mod.toml", b"x=1"),
            ],
        );
        let imported = import_pack(None, d.join("raw.zip").to_string_lossy().into(), opts())
            .await
            .unwrap();
        assert_ne!(existing.id, imported.id);
        assert!(!imported.installed);
        assert_eq!(instances::list_instances().len(), 2);
        assert_eq!(
            fs::read(instances::instance_game_dir(&existing.id).join("saves/Original/level.dat"))
                .unwrap(),
            b"keep me"
        );
        assert_eq!(
            fs::read(instances::instance_game_dir(&imported.id).join("saves/Imported/level.dat"))
                .unwrap(),
            b"imported world"
        );
        fs::write(storage::app_data_dir().join("instances.json"), b"damaged").unwrap();
        assert!(
            import_pack(None, d.join("raw.zip").to_string_lossy().into(), opts())
                .await
                .is_err()
        );
        assert_eq!(fs::read_dir(storage::instances_dir()).unwrap().count(), 2);
        assert_eq!(
            fs::read(storage::app_data_dir().join("instances.json")).unwrap(),
            b"damaged"
        );
    }
    #[test]
    fn transfer_guard_prevents_competing_mutations_and_releases_after_error() {
        let guard = hold("test-instance").unwrap();
        assert!(hold("test-instance").is_err());
        drop(guard);
        assert!(hold("test-instance").is_ok());
    }
    #[test]
    fn file_names_cannot_contain_directories() {
        assert_eq!(
            safe_file_name("mod [1.21]-2.0.jar").unwrap(),
            "mod [1.21]-2.0.jar"
        );
        for name in [
            "", "..", "../a.jar", "a/b.jar", "a\\b.jar", "C:/a.jar", "a.jar/", "NUL.jar",
        ] {
            assert!(safe_file_name(name).is_err(), "{name}");
        }
    }
    #[test]
    fn curseforge_fingerprint_ignores_only_specified_whitespace() {
        let d = TestDir::new();
        fs::write(d.join("one"), b"abcDEF123").unwrap();
        fs::write(d.join("two"), b"a b\tc\rD\nEF 123").unwrap();
        assert_eq!(
            fingerprint(&d.join("one")).unwrap(),
            fingerprint(&d.join("two")).unwrap()
        );
    }
    #[tokio::test]
    #[ignore = "Comprueba las APIs oficiales y descarga un mod en una carpeta temporal"]
    async fn official_catalogs_and_download_integrity() {
        let d = TestDir::new();
        let client = public_client().unwrap();
        let version: Value = client
            .get("https://api.modrinth.com/v2/version/OLaesh5y")
            .send()
            .await
            .unwrap()
            .error_for_status()
            .unwrap()
            .json()
            .await
            .unwrap();
        let file = &version["files"][0];
        let h1 = file["hashes"]["sha1"].as_str().unwrap();
        let h512 = file["hashes"]["sha512"].as_str().unwrap();
        download(
            &client,
            file["url"].as_str().unwrap(),
            &d.join("mod.jar"),
            h1,
            Some(h512),
            file["size"].as_u64().unwrap(),
        )
        .await
        .unwrap();
        assert_eq!(hashes(&d.join("mod.jar")).unwrap().0, h1);
        let lookup: Value = client
            .post("https://api.modrinth.com/v2/version_files")
            .json(&json!({"hashes":[h1],"algorithm":"sha1"}))
            .send()
            .await
            .unwrap()
            .error_for_status()
            .unwrap()
            .json()
            .await
            .unwrap();
        assert_eq!(lookup[h1]["project_id"], "idMHQ4n2");
        let matches = crate::content::curseforge::pack_api(
            "fingerprints",
            Some(json!({"fingerprints":[fingerprint(&d.join("mod.jar")).unwrap()]})),
        )
        .await
        .unwrap();
        assert!(matches["data"]["exactMatches"].is_array());
        let latest = crate::content::curseforge::pack_api("mods/306612/files?pageSize=1", None)
            .await
            .unwrap();
        let cf = &latest["data"][0];
        let file_id = cf["id"].as_u64().unwrap();
        let exact =
            crate::content::curseforge::pack_api(&format!("mods/306612/files/{file_id}"), None)
                .await
                .unwrap();
        assert_eq!(exact["data"]["id"], file_id);
        let project = crate::content::curseforge::pack_api("mods/306612", None)
            .await
            .unwrap();
        assert_eq!(project["data"]["classId"], 6);
        assert!(download(
            &client,
            file["url"].as_str().unwrap(),
            &d.join("bad.jar"),
            &"0".repeat(40),
            Some(h512),
            file["size"].as_u64().unwrap()
        )
        .await
        .is_err());
    }
}
