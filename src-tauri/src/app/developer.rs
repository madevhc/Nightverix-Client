use crate::app::platform::now_unix;
use serde::Serialize;
use std::fmt::Write as _;
use std::sync::{Mutex, OnceLock};
use tauri::{AppHandle, Emitter, Manager, WebviewWindow, WebviewWindowBuilder};

const MAX_LOG_ENTRIES: usize = 1_000;
const WINDOW_LABEL: &str = "developer";

#[derive(Serialize, Clone)]
#[serde(rename_all = "camelCase")]
pub struct DeveloperLogEntry {
    pub timestamp: i64,
    pub level: String,
    pub source: String,
    pub message: String,
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
pub struct DeveloperSnapshot {
    pub app_version: String,
    pub logs: Vec<DeveloperLogEntry>,
    pub running_instances: Vec<crate::game::process::RunningInstance>,
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
pub struct DeveloperCommandResult {
    pub output: String,
    pub level: String,
}

static LOGS: OnceLock<Mutex<Vec<DeveloperLogEntry>>> = OnceLock::new();

fn logs() -> &'static Mutex<Vec<DeveloperLogEntry>> {
    LOGS.get_or_init(|| Mutex::new(Vec::new()))
}

fn normalized_level(level: &str) -> &'static str {
    match level.trim().to_ascii_lowercase().as_str() {
        "error" => "error",
        "warn" | "warning" => "warn",
        _ => "info",
    }
}

pub fn record(level: &str, source: &str, message: impl Into<String>) {
    let mut message = message.into();
    const MAX_MESSAGE_LENGTH: usize = 12_000;
    if message.len() > MAX_MESSAGE_LENGTH {
        let boundary = (0..=MAX_MESSAGE_LENGTH)
            .rev()
            .find(|index| message.is_char_boundary(*index))
            .unwrap_or(0);
        message.truncate(boundary);
        message.push_str("\n… [línea truncada por Nightverix]");
    }

    let mut entries = logs().lock().unwrap();
    entries.push(DeveloperLogEntry {
        timestamp: now_unix(),
        level: normalized_level(level).to_string(),
        source: source.to_string(),
        message,
    });
    if entries.len() > MAX_LOG_ENTRIES {
        let overflow = entries.len() - MAX_LOG_ENTRIES;
        entries.drain(0..overflow);
    }
}

pub fn record_game_log(instance_id: &str, line: &str) {
    let upper = line.to_ascii_uppercase();
    let level = if upper.contains("[ERROR]") || upper.contains("/ERROR]") {
        "error"
    } else if upper.contains("[WARN]") || upper.contains("/WARN]") {
        "warn"
    } else {
        "info"
    };
    record(level, &game_source(instance_id), line);
}

/// Lo último que escribió el juego, útil cuando se cierra antes de crear su propio registro.
pub fn recent_game_output(instance_id: &str, since: i64, max_lines: usize) -> String {
    let source = game_source(instance_id);
    let entries = logs().lock().unwrap();
    let mut lines: Vec<&str> = entries
        .iter()
        .rev()
        .filter(|entry| entry.source == source && entry.timestamp >= since)
        .take(max_lines)
        .map(|entry| entry.message.as_str())
        .collect();
    lines.reverse();
    lines.join("\n")
}

fn game_source(instance_id: &str) -> String {
    format!("Minecraft {instance_id}")
}

fn snapshot() -> DeveloperSnapshot {
    DeveloperSnapshot {
        app_version: env!("CARGO_PKG_VERSION").to_string(),
        logs: logs().lock().unwrap().clone(),
        running_instances: crate::game::process::list_running_instances(),
    }
}

#[tauri::command]
pub async fn open_developer_window(app: AppHandle) -> Result<(), String> {
    let window = match app.get_webview_window(WINDOW_LABEL) {
        Some(window) => window,
        None => create_window(&app)?,
    };
    record("info", "Nightverix", "Ventana de desarrollo abierta.");
    let _ = window.show();
    let _ = window.set_focus();
    Ok(())
}

fn create_window(app: &AppHandle) -> Result<WebviewWindow, String> {
    let config = app
        .config()
        .app
        .windows
        .iter()
        .find(|window| window.label == WINDOW_LABEL)
        .ok_or("La ventana de desarrollo no está configurada.")?;
    WebviewWindowBuilder::from_config(app, config)
        .and_then(|builder| builder.build())
        .map_err(|error| error.to_string())
}

#[tauri::command]
pub fn get_developer_snapshot() -> DeveloperSnapshot {
    snapshot()
}

#[tauri::command]
pub fn record_developer_client_log(level: String, message: String) {
    record(&level, "Frontend", message);
}

#[tauri::command]
pub fn run_developer_command(app: AppHandle, command: String) -> DeveloperCommandResult {
    let command = command.trim().to_ascii_lowercase();
    let result = match command.as_str() {
        "" => DeveloperCommandResult { output: String::new(), level: "info".into() },
        "help" => DeveloperCommandResult {
            level: "info".into(),
            output: "Comandos disponibles:\n  help                Muestra esta ayuda\n  status              Estado del launcher\n  instances           Instancias Java activas\n  logs                Cantidad de registros capturados\n  reset-onboarding    Vuelve a mostrar la bienvenida\n  clear               Limpia el visor de registros".into(),
        },
        "status" => {
            let active = crate::game::process::list_running_instances();
            DeveloperCommandResult {
                level: "info".into(),
                output: format!("Nightverix Client v{}\nInstancias Java activas: {}\nRegistros capturados: {}", env!("CARGO_PKG_VERSION"), active.len(), logs().lock().unwrap().len()),
            }
        }
        "instances" => {
            let instances = crate::game::process::list_running_instances();
            let output = if instances.is_empty() {
                "No hay instancias Java activas.".into()
            } else {
                instances.into_iter().map(|instance| {
                    format!("{} · PID {} · versión {}", instance.instance_id, instance.pid, instance.version_id)
                }).collect::<Vec<_>>().join("\n")
            };
            DeveloperCommandResult { output, level: "info".into() }
        }
        "logs" => DeveloperCommandResult {
            output: format!("{} registros en memoria (máximo {}).", logs().lock().unwrap().len(), MAX_LOG_ENTRIES),
            level: "info".into(),
        },
        "reset-onboarding" => {
            let _ = app.emit_to("main", "developer-reset-onboarding", ());
            record("info", "Nightverix", "Se solicitó reiniciar la bienvenida.");
            DeveloperCommandResult {
                output: "Bienvenida reiniciada en la ventana principal.".into(),
                level: "info".into(),
            }
        }
        "clear" => {
            logs().lock().unwrap().clear();
            DeveloperCommandResult { output: "Visor de registros limpiado.".into(), level: "info".into() }
        }
        "orbit" => DeveloperCommandResult {
            level: "info".into(),
            output: "✦  SEÑAL RECIBIDA\n\n  NIGHTVERIX // ACTIVO\n  IP: 192.168.1.100/24\n  Servicio: Touko-JUNKOV2. Mensaje: Ok.\n\n✦  Fin de transmisión.".into(),
        },
        _ => DeveloperCommandResult {
            output: format!("Comando no reconocido: {command}\nEscribe help para ver los comandos disponibles."),
            level: "warn".into(),
        },
    };
    if !command.is_empty() {
        record(
            &result.level,
            "Comando",
            format!("> {command}\n{}", result.output),
        );
    }
    result
}

fn reports_dir() -> std::path::PathBuf {
    let dir = crate::app::storage::app_data_dir().join("debug-reports");
    let _ = std::fs::create_dir_all(&dir);
    dir
}

#[tauri::command]
pub fn export_developer_report() -> Result<String, String> {
    let snapshot = snapshot();
    let mut report = String::new();
    let _ = writeln!(report, "Nightverix Client — Informe de diagnóstico");
    let _ = writeln!(report, "Generado: {}", now_unix());
    let _ = writeln!(report, "Versión: {}", snapshot.app_version);
    let _ = writeln!(
        report,
        "Instancias Java activas: {}",
        snapshot.running_instances.len()
    );
    let _ = writeln!(report, "\n===== REGISTROS =====\n");
    for entry in snapshot.logs {
        let _ = writeln!(
            report,
            "[{}] [{}] [{}] {}",
            entry.timestamp,
            entry.level.to_uppercase(),
            entry.source,
            entry.message
        );
    }

    let path = reports_dir().join(format!("nightverix-diagnostic-{}.txt", now_unix()));
    std::fs::write(&path, report)
        .map_err(|error| format!("No se pudo crear el informe: {error}"))?;
    record(
        "info",
        "Nightverix",
        format!("Informe exportado: {}", path.display()),
    );
    Ok(path.to_string_lossy().to_string())
}

#[tauri::command]
pub fn open_developer_report(app: AppHandle, path: String) -> Result<(), String> {
    let path = std::path::PathBuf::from(path);
    let reports = reports_dir();
    if !path.starts_with(&reports) || !path.is_file() {
        return Err("El informe solicitado no pertenece a Nightverix.".into());
    }
    use tauri_plugin_opener::OpenerExt;
    app.opener()
        .open_path(path.to_string_lossy().to_string(), None::<&str>)
        .map_err(|error| format!("No se pudo abrir el informe: {error}"))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn long_lines_with_accents_are_truncated_without_panicking() {
        record("info", "prueba", format!("a{}", "ñ".repeat(10_000)));
        let entries = logs().lock().unwrap();
        let entry = entries
            .iter()
            .rfind(|entry| entry.source == "prueba")
            .unwrap();
        assert!(entry.message.ends_with("[línea truncada por Nightverix]"));
    }
}
