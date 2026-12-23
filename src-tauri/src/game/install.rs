use futures_util::StreamExt;
use reqwest::Client;
use serde::Deserialize;
use std::collections::HashMap;
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::Arc;
use tauri::{AppHandle, Emitter};

use crate::app::settings;
use crate::content::packs;
use crate::game::download::{
    download_file, emit_progress, extract_natives, Checksum, DownloadGuard,
};
use crate::game::instances::{self, Instance};
use crate::game::manifest::find_version_entry;
use crate::game::paths::{assets_dir, libraries_dir, natives_dir, versions_dir};
use crate::loaders::{fabric, forge};
use crate::minecraft::vanilla::{current_os_name, rules_allow, LibraryEntry, VersionDetail};

const ASSETS_URL: &str = "https://resources.download.minecraft.net";

#[derive(Deserialize)]
struct AssetObject {
    hash: String,
}

#[derive(Deserialize)]
struct AssetIndex {
    objects: HashMap<String, AssetObject>,
    #[serde(default, rename = "virtual")]
    is_virtual: bool,
    #[serde(default)]
    map_to_resources: bool,
}

#[tauri::command]
pub async fn download_instance(
    app: AppHandle,
    instance_id: String,
    request_id: Option<String>,
) -> Result<(), String> {
    let request_id = request_id.unwrap_or_else(|| uuid::Uuid::new_v4().to_string());
    let _download_guard = DownloadGuard::acquire(&instance_id, &request_id)?;
    let _transfer_guard = packs::hold(&instance_id)?;
    let instance = instances::get_instance(&instance_id)?;
    let client = Client::new();

    let detail = download_client(&app, &client, &instance.version_id).await?;
    download_libraries(&app, &client, &detail.libraries, &instance.version_id).await?;
    download_assets(&app, &client, &detail).await?;
    install_loader(&app, &client, &instance, &detail).await?;

    instances::mark_installed(&instance_id)?;
    emit_progress(&app, "done", 1, 1, "completo");
    let _ = app.emit("instances-changed", ());
    Ok(())
}

async fn download_client(
    app: &AppHandle,
    client: &Client,
    version_id: &str,
) -> Result<VersionDetail, String> {
    emit_progress(app, "manifest", 0, 1, version_id);
    let entry = find_version_entry(version_id).await?;
    let version_dir = versions_dir().join(version_id);

    let json_path = version_dir.join(format!("{version_id}.json"));
    download_file(client, &entry.url, &json_path, Checksum::Sha1(&entry.sha1)).await?;
    let json = std::fs::read_to_string(&json_path).map_err(|e| e.to_string())?;
    let detail: VersionDetail = serde_json::from_str(&json)
        .map_err(|e| format!("No se pudo interpretar el JSON de la versión: {e}"))?;

    emit_progress(app, "client", 0, 1, version_id);
    let jar_path = version_dir.join(format!("{version_id}.jar"));
    let artifact = &detail.downloads.client;
    download_file(
        client,
        &artifact.url,
        &jar_path,
        Checksum::Sha1(&artifact.sha1),
    )
    .await?;
    Ok(detail)
}

async fn download_libraries(
    app: &AppHandle,
    client: &Client,
    libraries: &[LibraryEntry],
    version_id: &str,
) -> Result<(), String> {
    let total = libraries.len() as u64;
    for (index, library) in libraries.iter().enumerate() {
        emit_progress(app, "libraries", index as u64, total, &library.name);
        if !rules_allow(&library.rules) {
            continue;
        }
        if let Some((artifact, relative_path)) = library.artifact() {
            let dest = libraries_dir().join(relative_path);
            download_file(client, &artifact.url, &dest, Checksum::Sha1(&artifact.sha1)).await?;
        }
        download_natives(client, library, version_id).await?;
    }
    Ok(())
}

async fn download_natives(
    client: &Client,
    library: &LibraryEntry,
    version_id: &str,
) -> Result<(), String> {
    let classifier = library
        .natives
        .as_ref()
        .and_then(|natives| natives.get(current_os_name()));
    let classifiers = library
        .downloads
        .as_ref()
        .and_then(|downloads| downloads.classifiers.as_ref());
    let (Some(classifier), Some(classifiers)) = (classifier, classifiers) else {
        return Ok(());
    };
    let Some(artifact) = classifiers.get(classifier) else {
        return Ok(());
    };

    let file_stem = library.name.replace([':', '.'], "_");
    let dest = libraries_dir().join(format!("{file_stem}-{classifier}.jar"));
    download_file(client, &artifact.url, &dest, Checksum::Sha1(&artifact.sha1)).await?;
    extract_natives(&dest, &natives_dir(version_id), &library.extract)
}

async fn download_assets(
    app: &AppHandle,
    client: &Client,
    detail: &VersionDetail,
) -> Result<(), String> {
    emit_progress(app, "assets", 0, 1, "índice de assets");
    let index_ref = &detail.asset_index;
    let index_path = assets_dir()
        .join("indexes")
        .join(format!("{}.json", index_ref.id));
    download_file(
        client,
        &index_ref.url,
        &index_path,
        Checksum::Sha1(&index_ref.sha1),
    )
    .await?;

    let json = std::fs::read_to_string(&index_path).map_err(|e| e.to_string())?;
    let index: AssetIndex = serde_json::from_str(&json)
        .map_err(|e| format!("No se pudo interpretar el índice de assets: {e}"))?;

    let total = index.objects.len() as u64;
    let completed = Arc::new(AtomicU64::new(0));
    let copy_to_legacy = index.is_virtual || index.map_to_resources;
    let concurrency = settings::load_app_settings()
        .concurrent_downloads
        .clamp(2, 16) as usize;

    let results: Vec<Result<(), String>> = futures_util::stream::iter(index.objects)
        .map(|(name, object)| {
            let client = client.clone();
            let completed = completed.clone();
            let app = app.clone();
            async move {
                download_asset(&client, &name, &object.hash, copy_to_legacy).await?;
                let done = completed.fetch_add(1, Ordering::SeqCst) + 1;
                emit_progress(&app, "assets", done, total, &name);
                Ok(())
            }
        })
        .buffer_unordered(concurrency)
        .collect()
        .await;

    results.into_iter().collect()
}

async fn download_asset(
    client: &Client,
    name: &str,
    hash: &str,
    copy_to_legacy: bool,
) -> Result<(), String> {
    let prefix = hash
        .get(0..2)
        .filter(|_| packs::valid_hash(hash, 40))
        .ok_or("El índice de assets contiene un hash no válido.")?;
    let dest = assets_dir().join("objects").join(prefix).join(hash);
    let url = format!("{ASSETS_URL}/{prefix}/{hash}");
    download_file(client, &url, &dest, Checksum::Sha1(hash)).await?;

    if copy_to_legacy {
        packs::safe_path(name)?;
        let legacy_dest = assets_dir().join("virtual").join("legacy").join(name);
        if let Some(parent) = legacy_dest.parent() {
            let _ = std::fs::create_dir_all(parent);
        }
        let _ = std::fs::copy(&dest, &legacy_dest);
    }
    Ok(())
}

async fn install_loader(
    app: &AppHandle,
    client: &Client,
    instance: &Instance,
    detail: &VersionDetail,
) -> Result<(), String> {
    match instance.loader.as_str() {
        "fabric" => {
            fabric::install(
                app,
                client,
                &instance.id,
                &instance.version_id,
                instance.loader_version.as_deref(),
            )
            .await
        }
        "forge" | "neoforge" => {
            let loader_version = instance
                .loader_version
                .as_deref()
                .ok_or("Falta la versión de Forge/NeoForge elegida.")?;
            forge::install(
                app,
                client,
                &instance.id,
                &instance.loader,
                &instance.version_id,
                loader_version,
                detail.required_java(),
            )
            .await
        }
        _ => Ok(()),
    }
}
