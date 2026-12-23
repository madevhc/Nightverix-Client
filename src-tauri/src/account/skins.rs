use serde::{Deserialize, Serialize};

use crate::account::auth;

pub(crate) const SKINS_URL: &str = "https://api.minecraftservices.com/minecraft/profile/skins";
const ACTIVE_SKIN_URL: &str = "https://api.minecraftservices.com/minecraft/profile/skins/active";
const ACTIVE_CAPE_URL: &str = "https://api.minecraftservices.com/minecraft/profile/capes/active";
const PROFILE_URL: &str = "https://api.minecraftservices.com/minecraft/profile";

#[derive(Serialize, Clone)]
#[serde(rename_all = "camelCase")]
pub struct SkinInfo {
    pub url: Option<String>,
    pub variant: String,
}

#[derive(Serialize, Clone)]
#[serde(rename_all = "camelCase")]
pub struct CapeInfo {
    pub id: String,
    pub url: String,
    pub alias: String,
    pub active: bool,
}

#[derive(Serialize, Clone)]
#[serde(rename_all = "camelCase")]
pub struct SkinAndCapes {
    pub skin: SkinInfo,
    pub capes: Vec<CapeInfo>,
}

#[derive(Deserialize)]
struct ProfileSkin {
    state: String,
    url: String,
    #[serde(default)]
    variant: String,
}

#[derive(Deserialize)]
struct ProfileCape {
    id: String,
    state: String,
    url: String,
    #[serde(default)]
    alias: String,
}

#[derive(Deserialize, Default)]
struct FullProfileResponse {
    #[serde(default)]
    skins: Vec<ProfileSkin>,
    #[serde(default)]
    capes: Vec<ProfileCape>,
}

#[derive(Deserialize, Default)]
#[serde(rename_all = "camelCase")]
struct MojangErrorResponse {
    error_message: Option<String>,
    error: Option<String>,
}

pub(crate) fn friendly_error(prefix: &str, status: reqwest::StatusCode, body: &str) -> String {
    let detail = serde_json::from_str::<MojangErrorResponse>(body)
        .ok()
        .and_then(|e| e.error_message.or(e.error))
        .unwrap_or_else(|| body.to_string());
    format!("{prefix} ({status}): {detail}")
}

fn profile_to_response(profile: FullProfileResponse) -> SkinAndCapes {
    let active_skin = profile.skins.iter().find(|s| s.state == "ACTIVE");
    let skin = SkinInfo {
        url: active_skin.map(|s| s.url.clone()),
        variant: active_skin
            .map(|s| s.variant.to_lowercase())
            .unwrap_or_else(|| "classic".to_string()),
    };
    let capes = profile
        .capes
        .into_iter()
        .map(|c| CapeInfo {
            active: c.state == "ACTIVE",
            id: c.id,
            url: c.url,
            alias: c.alias,
        })
        .collect();
    SkinAndCapes { skin, capes }
}

pub(crate) fn normalize_variant(variant: &str) -> Result<&'static str, String> {
    match variant.to_lowercase().as_str() {
        "classic" => Ok("classic"),
        "slim" => Ok("slim"),
        _ => Err("El modelo tiene que ser 'classic' o 'slim'.".to_string()),
    }
}

async fn fetch_profile(token: &str) -> Result<FullProfileResponse, String> {
    let client = reqwest::Client::new();
    let res = client
        .get(PROFILE_URL)
        .bearer_auth(token)
        .send()
        .await
        .map_err(|e| format!("No se pudo consultar el perfil: {e}"))?;

    let status = res.status();
    if !status.is_success() {
        let body = res.text().await.unwrap_or_default();
        return Err(friendly_error("No se pudo leer el perfil", status, &body));
    }

    res.json()
        .await
        .map_err(|e| format!("Respuesta inesperada al leer el perfil: {e}"))
}

#[tauri::command]
pub async fn get_skin_info(account_id: String) -> Result<SkinAndCapes, String> {
    if account_id == crate::account::local_skins::ACCOUNT_ID {
        return crate::account::local_skins::info();
    }
    let account = auth::ensure_fresh_account(&account_id).await?;
    let profile = fetch_profile(&account.mc_access_token).await?;
    Ok(profile_to_response(profile))
}

#[tauri::command]
pub async fn set_skin_variant(account_id: String, variant: String) -> Result<SkinAndCapes, String> {
    if account_id == crate::account::local_skins::ACCOUNT_ID {
        return crate::account::local_skins::variant(&variant);
    }
    let variant = normalize_variant(&variant)?;
    let account = auth::ensure_fresh_account(&account_id).await?;

    let current = fetch_profile(&account.mc_access_token).await?;
    let current_url = current
        .skins
        .iter()
        .find(|s| s.state == "ACTIVE")
        .map(|s| s.url.clone())
        .ok_or_else(|| "No tenés una skin personalizada todavía — subí una primero.".to_string())?;

    let client = reqwest::Client::new();
    let res = client
        .post(SKINS_URL)
        .bearer_auth(&account.mc_access_token)
        .json(&serde_json::json!({ "variant": variant, "url": current_url }))
        .send()
        .await
        .map_err(|e| format!("No se pudo cambiar el modelo: {e}"))?;

    let status = res.status();
    if !status.is_success() {
        let body = res.text().await.unwrap_or_default();
        return Err(friendly_error(
            "Mojang rechazó el cambio de modelo",
            status,
            &body,
        ));
    }

    let profile: FullProfileResponse = res
        .json()
        .await
        .map_err(|e| format!("Respuesta inesperada al cambiar el modelo: {e}"))?;
    Ok(profile_to_response(profile))
}

pub(crate) async fn upload_skin_bytes(
    account_id: &str,
    bytes: Vec<u8>,
    variant: &str,
) -> Result<SkinAndCapes, String> {
    let variant = normalize_variant(variant)?;
    crate::account::local_skins::validate_png(&bytes, variant)?;
    if account_id == crate::account::local_skins::ACCOUNT_ID {
        return crate::account::local_skins::equip(&bytes, variant);
    }
    let account = auth::ensure_fresh_account(account_id).await?;

    let part = reqwest::multipart::Part::bytes(bytes)
        .file_name("skin.png")
        .mime_str("image/png")
        .map_err(|e| format!("Error interno al preparar la subida: {e}"))?;
    let form = reqwest::multipart::Form::new()
        .text("variant", variant.to_string())
        .part("file", part);

    let client = reqwest::Client::new();
    let res = client
        .post(SKINS_URL)
        .bearer_auth(&account.mc_access_token)
        .multipart(form)
        .send()
        .await
        .map_err(|e| format!("No se pudo subir la skin: {e}"))?;

    let status = res.status();
    if !status.is_success() {
        let body = res.text().await.unwrap_or_default();
        return Err(friendly_error("Mojang rechazó la skin", status, &body));
    }

    let profile: FullProfileResponse = res
        .json()
        .await
        .map_err(|e| format!("Respuesta inesperada al subir la skin: {e}"))?;
    Ok(profile_to_response(profile))
}

#[tauri::command]
pub async fn upload_skin(
    account_id: String,
    file_path: String,
    variant: String,
) -> Result<SkinAndCapes, String> {
    let variant = normalize_variant(&variant)?;

    let bytes = crate::account::local_skins::read_png(&file_path, variant)?;

    upload_skin_bytes(&account_id, bytes, variant).await
}

#[tauri::command]
pub async fn reset_skin(account_id: String) -> Result<(), String> {
    if account_id == crate::account::local_skins::ACCOUNT_ID {
        return crate::account::local_skins::reset();
    }
    let account = auth::ensure_fresh_account(&account_id).await?;
    let client = reqwest::Client::new();
    let res = client
        .delete(ACTIVE_SKIN_URL)
        .bearer_auth(&account.mc_access_token)
        .send()
        .await
        .map_err(|e| format!("No se pudo restablecer la skin: {e}"))?;

    let status = res.status();
    if !status.is_success() && status.as_u16() != 204 {
        let body = res.text().await.unwrap_or_default();
        return Err(friendly_error(
            "Mojang rechazó el restablecimiento",
            status,
            &body,
        ));
    }
    Ok(())
}

#[tauri::command]
pub async fn set_active_cape(account_id: String, cape_id: String) -> Result<(), String> {
    let account = auth::ensure_fresh_account(&account_id).await?;
    let client = reqwest::Client::new();
    let res = client
        .put(ACTIVE_CAPE_URL)
        .bearer_auth(&account.mc_access_token)
        .json(&serde_json::json!({ "capeId": cape_id }))
        .send()
        .await
        .map_err(|e| format!("No se pudo equipar la capa: {e}"))?;

    let status = res.status();
    if !status.is_success() {
        let body = res.text().await.unwrap_or_default();
        return Err(friendly_error(
            "Mojang rechazó el cambio de capa",
            status,
            &body,
        ));
    }
    Ok(())
}

#[tauri::command]
pub async fn hide_cape(account_id: String) -> Result<(), String> {
    let account = auth::ensure_fresh_account(&account_id).await?;
    let client = reqwest::Client::new();
    let res = client
        .delete(ACTIVE_CAPE_URL)
        .bearer_auth(&account.mc_access_token)
        .send()
        .await
        .map_err(|e| format!("No se pudo ocultar la capa: {e}"))?;

    let status = res.status();
    if !status.is_success() && status.as_u16() != 204 {
        let body = res.text().await.unwrap_or_default();
        return Err(friendly_error(
            "Mojang rechazó ocultar la capa",
            status,
            &body,
        ));
    }
    Ok(())
}
