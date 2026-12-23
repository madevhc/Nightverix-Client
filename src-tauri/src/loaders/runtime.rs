use std::path::{Path, PathBuf};
use tauri::{AppHandle, Manager};

pub const RUNTIME_MC_VERSIONS: [&str; 28] = [
    "1.16.5", "1.17.1", "1.18.1", "1.18.2", "1.19", "1.19.1", "1.19.2", "1.19.3", "1.19.4", "1.20",
    "1.20.1", "1.20.2", "1.20.3", "1.20.4", "1.20.5", "1.20.6", "1.21", "1.21.1", "1.21.2",
    "1.21.3", "1.21.4", "1.21.5", "1.21.6", "1.21.7", "1.21.8", "1.21.9", "1.21.10", "1.21.11",
];
/// Versiones con LWJGL 2: la interfaz solo está preparada para ellas en Vanilla.
const VANILLA_ONLY_MC_VERSIONS: [&str; 3] = ["1.7.10", "1.8.9", "1.12.2"];
const RUNTIME_FILENAME: &str = "nightverix-runtime.jar";

const RUNTIME_LOADERS: [&str; 4] = ["vanilla", "fabric", "forge", "neoforge"];

pub fn supported(loader: &str, version_id: &str) -> bool {
    if VANILLA_ONLY_MC_VERSIONS.contains(&version_id) {
        return loader == "vanilla";
    }
    let unsupported_forge = loader == "forge" && matches!(version_id, "1.16.5" | "1.17.1");
    !unsupported_forge
        && RUNTIME_LOADERS.contains(&loader)
        && RUNTIME_MC_VERSIONS.contains(&version_id)
}

pub fn agent_arg(runtime_jar: &Path, loader: &str, version_id: &str) -> String {
    format!("-javaagent:{}={loader}@{version_id}", runtime_jar.display())
}

/// Windows devuelve la carpeta de instalación como `\\?\C:\...` y Java no acepta rutas con ese prefijo.
fn without_verbatim_prefix(path: &Path) -> PathBuf {
    let text = path.to_string_lossy();
    if let Some(share) = text.strip_prefix(r"\\?\UNC\") {
        return PathBuf::from(format!(r"\\{share}"));
    }
    match text.strip_prefix(r"\\?\") {
        Some(plain) => PathBuf::from(plain),
        None => path.to_path_buf(),
    }
}

pub fn bootstrap_jar(app: &AppHandle) -> Result<PathBuf, String> {
    let development = PathBuf::from(env!("CARGO_MANIFEST_DIR"))
        .join("resources")
        .join("runtime")
        .join(RUNTIME_FILENAME);
    if cfg!(debug_assertions) && development.is_file() {
        return Ok(development);
    }

    if let Ok(resources) = app.path().resource_dir() {
        let bundled = resources.join("runtime").join(RUNTIME_FILENAME);
        if bundled.is_file() {
            return Ok(without_verbatim_prefix(&bundled));
        }
    }

    if development.is_file() {
        return Ok(development);
    }

    Err("Falta Nightverix Runtime. Genera el archivo con: npm run build:runtime".into())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn supports_every_loader_on_its_versions() {
        for loader in RUNTIME_LOADERS {
            assert!(supported(loader, "1.18.1"));
            assert!(supported(loader, "1.21.11"));
            assert_eq!(supported(loader, "1.12.2"), loader == "vanilla");
            assert_eq!(supported(loader, "1.7.10"), loader == "vanilla");
            assert!(!supported(loader, "1.9.4"));
            assert!(!supported(loader, "26.2"));
        }
        assert!(!supported("quilt", "1.21.11"));
        assert!(supported("fabric", "1.16.5"));
        assert!(!supported("forge", "1.16.5"));
    }

    #[test]
    fn every_supported_version_has_its_names_table() {
        let tables = Path::new(env!("CARGO_MANIFEST_DIR"))
            .join("../nightverix-runtime/src/main/resources/nightverix/names");
        for version in RUNTIME_MC_VERSIONS
            .into_iter()
            .chain(VANILLA_ONLY_MC_VERSIONS)
        {
            assert!(tables.join(format!("{version}.tsv")).is_file(), "{version}");
        }
    }

    #[test]
    fn agent_argument_names_the_loader_and_version() {
        assert_eq!(
            agent_arg(
                Path::new("runtime dir/nightverix-runtime.jar"),
                "forge",
                "1.20.1"
            ),
            "-javaagent:runtime dir/nightverix-runtime.jar=forge@1.20.1"
        );
    }

    #[test]
    fn java_receives_paths_without_the_windows_prefix() {
        let clean = |path: &str| without_verbatim_prefix(Path::new(path));
        assert_eq!(
            clean(r"\\?\C:\Users\Ana\Nightverix Client\runtime\nightverix-runtime.jar"),
            Path::new(r"C:\Users\Ana\Nightverix Client\runtime\nightverix-runtime.jar")
        );
        assert_eq!(
            clean(r"\\?\UNC\servidor\juegos"),
            Path::new(r"\\servidor\juegos")
        );
        assert_eq!(
            clean("/usr/lib/Nightverix Client"),
            Path::new("/usr/lib/Nightverix Client")
        );
    }
}
