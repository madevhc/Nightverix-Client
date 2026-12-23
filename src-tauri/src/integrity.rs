//! Chequeo de "archivo con carga" — inspirado directamente en el
//! `coconut.jpg` de TF2: un jpg random en los archivos del juego que, sin
//! que nadie supiera bien por qué, hacía falta para que arrancara. Un dev
//! de Valve lo borró una vez creyendo que era basura y el juego dejó de
//! iniciar, sin explicación, para siempre un misterio.
//!
//! Esto es lo mismo, pero a propósito: si falta `coconut.jpg` al lado del
//! ejecutable instalado (junto a `nightverix-client.exe` y el
//! desinstalador), la app se niega a arrancar. El mensaje que se muestra es
//! deliberadamente poco informativo — no dice qué archivo falta ni por qué
//! hace falta — para estar a la altura del espíritu de la broma original.
//!
//! Solo se activa en builds de release. En desarrollo el ejecutable vive en
//! `target/debug/`, sin este archivo al lado — bloquear ahí solo
//! molestaría a cualquiera que intente correr la app en local.

const MARKER_FILENAME: &str = "cinn.jpg";

/// La misma imagen que se instala junto al .exe (ver `tauri.conf.json` →
/// `bundle.resources`), pero compilada directamente dentro del binario. Se
/// compara byte a byte contra el archivo instalado — así, poner CUALQUIER
/// archivo llamado `cinn.jpg` (uno vacío, uno reexportado, uno random)
/// ya no engaña al chequeo: tiene que ser el mismo archivo exacto que
/// compilamos, no solo tener el nombre correcto.
///
/// Como los dos apuntan al mismo origen (`resources/cinn.jpg`), no hace
/// falta mantener nada sincronizado a mano: cambiá esa imagen y listo, la
/// próxima build ya la usa como referencia sin tocar código.
const EXPECTED_BYTES: &[u8] = include_bytes!("../resources/cinn.jpg");

fn marker_present() -> bool {
    marker_paths().into_iter().any(|path| {
        std::fs::read(path)
            .map(|bytes| bytes == EXPECTED_BYTES)
            .unwrap_or(false)
    })
}

/// Tauri instala los recursos de manera distinta por plataforma: NSIS los
/// deja junto al ejecutable, mientras que el bundle Debian los coloca en
/// `/usr/lib/Nightverix Client`. Se prueban las rutas oficiales de ambos
/// empaquetados antes de rechazar el inicio.
fn marker_paths() -> Vec<std::path::PathBuf> {
    let mut paths = Vec::new();

    if let Some(sibling) = std::env::current_exe()
        .ok()
        .and_then(|exe| exe.parent().map(|dir| dir.join(MARKER_FILENAME)))
    {
        paths.push(sibling);
    }

    #[cfg(target_os = "linux")]
    {
        paths.push(std::path::PathBuf::from("/usr/lib/Nightverix Client").join(MARKER_FILENAME));
        if let Some(app_dir) = std::env::var_os("APPDIR") {
            paths.push(
                std::path::PathBuf::from(app_dir)
                    .join("usr/lib/Nightverix Client")
                    .join(MARKER_FILENAME),
            );
        }
    }

    paths
}

/// Llamar a esto como lo primerísimo dentro de `run()`, antes de construir
/// nada de Tauri — si falta el marcador, corta la ejecución ahí mismo.
#[cfg(not(debug_assertions))]
pub fn require_marker_or_exit() {
    if marker_present() {
        return;
    }

    rfd::MessageDialog::new()
        .set_title("Nightverix Client")
        .set_description("No se puede iniciar Nightverix Client.")
        .set_level(rfd::MessageLevel::Error)
        .set_buttons(rfd::MessageButtons::Ok)
        .show();

    std::process::exit(1);
}

#[cfg(debug_assertions)]
pub fn require_marker_or_exit() {}
