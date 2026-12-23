use serde::Deserialize;

const INSTALLER_KEYS: [&str; 4] = ["processors", "data", "spec", "mirrorList"];

#[derive(Deserialize)]
pub struct InstallProfile {
    pub version: String,
}

pub fn looks_like_install_profile(value: &serde_json::Value) -> bool {
    value
        .as_object()
        .is_some_and(|object| INSTALLER_KEYS.iter().any(|key| object.contains_key(*key)))
}
