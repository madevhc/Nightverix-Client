use futures_util::StreamExt;
use sha1::{Digest, Sha1};
use sha2::Sha256;
use std::path::{Path, PathBuf};
use std::sync::Mutex;
use tauri::{AppHandle, Emitter};
use tokio::io::AsyncWriteExt;

use crate::minecraft::vanilla::ExtractRule;

#[derive(Clone, Copy)]
pub enum Checksum<'a> {
    Sha1(&'a str),
    Sha256(&'a str),
}

impl Checksum<'_> {
    fn expected(&self) -> &str {
        match self {
            Self::Sha1(value) | Self::Sha256(value) => value.trim(),
        }
    }

    fn hasher(&self) -> Hasher {
        match self {
            Self::Sha1(_) => Hasher::Sha1(Sha1::new()),
            Self::Sha256(_) => Hasher::Sha256(Sha256::new()),
        }
    }

    fn matches_file(&self, path: &Path) -> bool {
        let Ok(bytes) = std::fs::read(path) else {
            return false;
        };
        let mut hasher = self.hasher();
        hasher.update(&bytes);
        self.accepts(hasher)
    }

    fn accepts(&self, hasher: Hasher) -> bool {
        hasher.finish().eq_ignore_ascii_case(self.expected())
    }
}

enum Hasher {
    Sha1(Sha1),
    Sha256(Sha256),
}

impl Hasher {
    fn update(&mut self, bytes: &[u8]) {
        match self {
            Self::Sha1(hasher) => hasher.update(bytes),
            Self::Sha256(hasher) => hasher.update(bytes),
        }
    }

    fn finish(self) -> String {
        match self {
            Self::Sha1(hasher) => hex::encode(hasher.finalize()),
            Self::Sha256(hasher) => hex::encode(hasher.finalize()),
        }
    }
}

pub async fn download_file(
    client: &reqwest::Client,
    url: &str,
    dest: &Path,
    checksum: Checksum<'_>,
) -> Result<(), String> {
    if checksum.matches_file(dest) {
        return Ok(());
    }
    if let Some(parent) = dest.parent() {
        std::fs::create_dir_all(parent).map_err(|e| e.to_string())?;
    }

    let mut partial = dest.as_os_str().to_owned();
    partial.push(".part");
    let partial = PathBuf::from(partial);
    let result = match download_verified(client, url, &partial, checksum).await {
        Ok(()) => tokio::fs::rename(&partial, dest)
            .await
            .map_err(|e| e.to_string()),
        Err(error) => Err(error),
    };
    if result.is_err() {
        let _ = tokio::fs::remove_file(&partial).await;
    }
    result
}

async fn download_verified(
    client: &reqwest::Client,
    url: &str,
    partial: &Path,
    checksum: Checksum<'_>,
) -> Result<(), String> {
    let response = client
        .get(url)
        .send()
        .await
        .map_err(|e| format!("Fallo al descargar {url}: {e}"))?;
    if !response.status().is_success() {
        return Err(format!("Descarga fallida ({}): {url}", response.status()));
    }

    let mut file = tokio::fs::File::create(partial)
        .await
        .map_err(|e| e.to_string())?;
    let mut hasher = checksum.hasher();
    let mut stream = response.bytes_stream();
    while let Some(chunk) = stream.next().await {
        let chunk = chunk.map_err(|e| format!("Error de red descargando {url}: {e}"))?;
        hasher.update(&chunk);
        file.write_all(&chunk).await.map_err(|e| e.to_string())?;
    }
    file.flush().await.map_err(|e| e.to_string())?;

    if !checksum.accepts(hasher) {
        return Err(format!(
            "La descarga no supera la verificación de integridad y se ha descartado: {url}"
        ));
    }
    Ok(())
}

pub async fn fetch_maven_sha1(client: &reqwest::Client, url: &str) -> Result<String, String> {
    let checksum_url = format!("{url}.sha1");
    let body = client
        .get(&checksum_url)
        .send()
        .await
        .and_then(reqwest::Response::error_for_status)
        .map_err(|e| format!("No se pudo obtener la suma de verificación de {url}: {e}"))?
        .text()
        .await
        .map_err(|e| e.to_string())?;
    parse_sha1(&body).ok_or_else(|| format!("Suma de verificación no válida: {checksum_url}"))
}

fn parse_sha1(body: &str) -> Option<String> {
    let value = body.split_whitespace().next()?;
    let is_sha1 = value.len() == 40 && value.bytes().all(|b| b.is_ascii_hexdigit());
    is_sha1.then(|| value.to_string())
}

static ACTIVE_DOWNLOAD: Mutex<Option<(String, String)>> = Mutex::new(None);

pub struct DownloadGuard;

impl DownloadGuard {
    pub fn acquire(id: &str, request_id: &str) -> Result<Self, String> {
        if request_id.len() > 128 {
            return Err("Identificador de descarga no válido.".into());
        }
        let mut active = ACTIVE_DOWNLOAD.lock().map_err(|e| e.to_string())?;
        if active.is_some() {
            return Err("Ya hay una instancia descargándose. Espera a que termine.".into());
        }
        *active = Some((id.to_owned(), request_id.to_owned()));
        Ok(Self)
    }
}

impl Drop for DownloadGuard {
    fn drop(&mut self) {
        if let Ok(mut active) = ACTIVE_DOWNLOAD.lock() {
            *active = None;
        }
    }
}

pub fn emit_progress(app: &AppHandle, stage: &str, current: u64, total: u64, detail: &str) {
    let ids = if stage == "java" {
        None
    } else {
        ACTIVE_DOWNLOAD.lock().ok().and_then(|id| id.clone())
    };
    let (instance_id, request_id) = ids.map(|(i, r)| (Some(i), Some(r))).unwrap_or((None, None));
    let _ = app.emit(
        "download-progress",
        serde_json::json!({ "instanceId": instance_id, "requestId": request_id, "stage": stage, "current": current, "total": total, "detail": detail }),
    );
}

pub fn extract_natives(
    jar_path: &Path,
    dest_dir: &Path,
    extract_rule: &Option<ExtractRule>,
) -> Result<(), String> {
    let file = std::fs::File::open(jar_path).map_err(|e| e.to_string())?;
    let mut archive = zip::ZipArchive::new(file).map_err(|e| e.to_string())?;
    let excludes = extract_rule
        .as_ref()
        .map(|r| r.exclude.clone())
        .unwrap_or_default();

    for i in 0..archive.len() {
        let mut entry = archive.by_index(i).map_err(|e| e.to_string())?;
        let name = entry.name().to_string();

        if name.starts_with("META-INF/") || excludes.iter().any(|ex| name.starts_with(ex.as_str()))
        {
            continue;
        }
        if entry.is_dir() {
            continue;
        }

        let relative_path = entry
            .enclosed_name()
            .ok_or_else(|| format!("Ruta no segura en la librería nativa: {name}"))?;
        let out_path = dest_dir.join(relative_path);
        if let Some(parent) = out_path.parent() {
            std::fs::create_dir_all(parent).map_err(|e| e.to_string())?;
        }
        let mut out_file = std::fs::File::create(&out_path).map_err(|e| e.to_string())?;
        std::io::copy(&mut entry, &mut out_file).map_err(|e| e.to_string())?;
    }
    Ok(())
}

#[cfg(test)]
mod download_guard_tests {
    use super::*;
    #[test]
    fn competing_downloads_rejected_and_request_released_on_drop() {
        let first = DownloadGuard::acquire("first", "request-a").unwrap();
        assert!(DownloadGuard::acquire("first", "request-b").is_err());
        assert!(DownloadGuard::acquire("second", "request-c").is_err());
        assert_eq!(
            ACTIVE_DOWNLOAD.lock().unwrap().as_ref().unwrap().1,
            "request-a"
        );
        drop(first);
        let second = DownloadGuard::acquire("second", "request-c").unwrap();
        drop(second);
        assert!(ACTIVE_DOWNLOAD.lock().unwrap().is_none());
    }
}

#[cfg(test)]
mod integrity_tests {
    use super::*;
    use std::io::Write;
    use tokio::io::AsyncReadExt;

    const BODY: &[u8] = b"contenido";

    async fn serve_once() -> String {
        let listener = tokio::net::TcpListener::bind("127.0.0.1:0").await.unwrap();
        let address = listener.local_addr().unwrap();
        tokio::spawn(async move {
            let (mut socket, _) = listener.accept().await.unwrap();
            let _ = socket.read(&mut [0; 2048]).await;
            let header = format!(
                "HTTP/1.1 200 OK\r\nContent-Length: {}\r\nConnection: close\r\n\r\n",
                BODY.len()
            );
            socket.write_all(header.as_bytes()).await.unwrap();
            socket.write_all(BODY).await.unwrap();
        });
        format!("http://{address}/archivo.jar")
    }

    fn temp_dir() -> PathBuf {
        let dir = std::env::temp_dir().join(format!("nv-download-{}", uuid::Uuid::new_v4()));
        std::fs::create_dir_all(&dir).unwrap();
        dir
    }

    #[tokio::test]
    async fn tampered_downloads_never_reach_their_destination() {
        let dir = temp_dir();
        let dest = dir.join("archivo.jar");
        let client = reqwest::Client::builder().no_proxy().build().unwrap();

        let wrong = "0".repeat(64);
        let error = download_file(
            &client,
            &serve_once().await,
            &dest,
            Checksum::Sha256(&wrong),
        )
        .await
        .unwrap_err();
        assert!(error.contains("integridad"));
        assert_eq!(std::fs::read_dir(&dir).unwrap().count(), 0);

        let sha1 = hex::encode(Sha1::digest(BODY));
        download_file(&client, &serve_once().await, &dest, Checksum::Sha1(&sha1))
            .await
            .unwrap();
        assert_eq!(std::fs::read(&dest).unwrap(), BODY);
        std::fs::remove_dir_all(dir).unwrap();
    }

    #[test]
    fn maven_checksums_are_validated() {
        let sha1 = "a".repeat(40);
        assert_eq!(
            parse_sha1(&format!("{sha1}  archivo.jar\n")),
            Some(sha1.clone())
        );
        assert_eq!(parse_sha1("<html>no encontrado</html>"), None);
        assert_eq!(parse_sha1(""), None);
    }

    #[test]
    fn native_libraries_cannot_escape_their_directory() {
        let dir = temp_dir();
        let jar = dir.join("natives.jar");
        let mut zip = zip::ZipWriter::new(std::fs::File::create(&jar).unwrap());
        zip.start_file("../fuera.dll", zip::write::SimpleFileOptions::default())
            .unwrap();
        zip.write_all(b"x").unwrap();
        zip.finish().unwrap();
        assert!(extract_natives(&jar, &dir.join("natives"), &None).is_err());
        assert!(!dir.join("fuera.dll").exists());
        std::fs::remove_dir_all(dir).unwrap();
    }
}
