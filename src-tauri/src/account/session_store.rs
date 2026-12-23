use base64::engine::general_purpose::STANDARD;
use base64::Engine;
use serde::{Deserialize, Serialize};
use std::path::PathBuf;
use std::sync::Mutex;

use crate::account::auth::StoredAccount;
use crate::app::{protection, settings, storage};

#[derive(Serialize, Deserialize, Default, Clone)]
pub struct AccountsFile {
    pub accounts: Vec<StoredAccount>,
    pub active_id: Option<String>,
}

#[derive(Serialize, Deserialize)]
struct ProtectedFile {
    protected: String,
}

static SESSION: Mutex<Option<AccountsFile>> = Mutex::new(None);

fn accounts_path() -> PathBuf {
    storage::app_data_dir().join("accounts.json")
}

pub fn load() -> AccountsFile {
    if settings::load_app_settings().remember_session {
        return read_from_disk();
    }
    remove_from_disk();
    session().clone().unwrap_or_default()
}

pub fn save(file: &AccountsFile) -> Result<(), String> {
    if settings::load_app_settings().remember_session {
        return write_to_disk(file);
    }
    *session() = Some(file.clone());
    Ok(())
}

pub fn clear() -> Result<(), String> {
    *session() = None;
    let path = accounts_path();
    if path.exists() {
        std::fs::remove_file(path)
            .map_err(|e| format!("No se pudieron borrar las sesiones guardadas: {e}"))?;
    }
    Ok(())
}

pub fn persist_session() -> Result<(), String> {
    match session().take() {
        Some(file) => write_to_disk(&file),
        None => Ok(()),
    }
}

fn session() -> std::sync::MutexGuard<'static, Option<AccountsFile>> {
    SESSION
        .lock()
        .unwrap_or_else(std::sync::PoisonError::into_inner)
}

fn read_from_disk() -> AccountsFile {
    let Ok(bytes) = std::fs::read(accounts_path()) else {
        return AccountsFile::default();
    };
    if let Ok(envelope) = serde_json::from_slice::<ProtectedFile>(&bytes) {
        return decode(&envelope).unwrap_or_default();
    }

    let legacy: Option<AccountsFile> = serde_json::from_slice(&bytes).ok();
    if let Some(file) = &legacy {
        let _ = write_to_disk(file);
    }
    legacy.unwrap_or_default()
}

fn decode(envelope: &ProtectedFile) -> Option<AccountsFile> {
    let protected = STANDARD.decode(&envelope.protected).ok()?;
    let plain = protection::unprotect(&protected).ok()?;
    serde_json::from_slice(&plain).ok()
}

fn write_to_disk(file: &AccountsFile) -> Result<(), String> {
    let plain = serde_json::to_vec(file).map_err(|e| e.to_string())?;
    let envelope = ProtectedFile {
        protected: STANDARD.encode(protection::protect(&plain)?),
    };
    let json = serde_json::to_vec(&envelope).map_err(|e| e.to_string())?;
    protection::write_private_file(&accounts_path(), &json)
        .map_err(|e| format!("No se pudo guardar la sesión: {e}"))
}

fn remove_from_disk() {
    let path = accounts_path();
    if path.exists() {
        let _ = std::fs::remove_file(path);
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::account::auth;
    use crate::app::settings::{set_app_settings, LauncherAppSettings};

    fn account(id: &str) -> StoredAccount {
        StoredAccount {
            id: id.into(),
            mc_uuid: format!("uuid-{id}"),
            username: id.into(),
            ms_refresh_token: "secreto-refresh".into(),
            mc_access_token: "secreto-access".into(),
            mc_access_token_expires_at: 0,
        }
    }

    fn two_accounts() -> AccountsFile {
        AccountsFile {
            accounts: vec![account("uno"), account("dos")],
            active_id: Some("uno".into()),
        }
    }

    fn remember(enabled: bool) {
        set_app_settings(LauncherAppSettings {
            remember_session: enabled,
            ..Default::default()
        })
        .unwrap();
    }

    fn with_data_root(test: impl FnOnce()) {
        let dir = std::env::temp_dir().join(format!("nv-session-{}", uuid::Uuid::new_v4()));
        std::fs::create_dir_all(&dir).unwrap();
        {
            let _root = storage::test_support::DataRoot::new(&dir);
            *session() = None;
            test();
            *session() = None;
        }
        std::fs::remove_dir_all(dir).unwrap();
    }

    #[test]
    fn plaintext_accounts_are_migrated_and_unreadable_at_a_glance() {
        with_data_root(|| {
            storage::write_json(&accounts_path(), &two_accounts()).unwrap();
            assert_eq!(load().accounts.len(), 2);
            let raw = std::fs::read_to_string(accounts_path()).unwrap();
            assert!(!raw.contains("secreto-refresh"));
            assert_eq!(load().accounts[0].ms_refresh_token, "secreto-refresh");
            #[cfg(unix)]
            {
                use std::os::unix::fs::PermissionsExt;
                let mode = std::fs::metadata(accounts_path())
                    .unwrap()
                    .permissions()
                    .mode();
                assert_eq!(mode & 0o777, 0o600);
            }
        });
    }

    #[test]
    fn logout_forgets_only_the_active_account() {
        with_data_root(|| {
            save(&two_accounts()).unwrap();
            auth::logout_account().unwrap();
            let file = load();
            assert!(file.active_id.is_none());
            assert_eq!(file.accounts.len(), 1);
            assert_eq!(file.accounts[0].id, "dos");
        });
    }

    #[test]
    fn sessions_stay_in_memory_when_they_should_not_be_remembered() {
        with_data_root(|| {
            save(&two_accounts()).unwrap();
            remember(false);
            assert!(load().accounts.is_empty());
            save(&two_accounts()).unwrap();
            assert!(!accounts_path().exists());
            assert_eq!(load().accounts.len(), 2);
            remember(true);
            assert!(accounts_path().exists());
            assert_eq!(load().accounts.len(), 2);
        });
    }
}
