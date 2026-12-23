use std::path::Path;

const CURSEFORGE_KEY_FILE: &str = "secrets/curseforge.key";
const CURSEFORGE_KEY_VARIABLE: &str = "CURSEFORGE_API_KEY";

fn main() {
    embed_curseforge_key();
    tauri_build::build()
}

fn embed_curseforge_key() {
    println!("cargo:rerun-if-changed=secrets");
    println!("cargo:rerun-if-env-changed={CURSEFORGE_KEY_VARIABLE}");

    let key = std::env::var(CURSEFORGE_KEY_VARIABLE)
        .ok()
        .filter(|key| !key.trim().is_empty())
        .or_else(|| std::fs::read_to_string(Path::new(CURSEFORGE_KEY_FILE)).ok())
        .unwrap_or_default();
    if key.trim().is_empty() {
        println!("cargo:warning=Falta {CURSEFORGE_KEY_FILE}: CurseForge no estará disponible.");
    }
    println!("cargo:rustc-env={CURSEFORGE_KEY_VARIABLE}={}", key.trim());
}
