use serde::{Deserialize, Serialize};
use std::path::{Path, PathBuf};
use std::sync::{Mutex, OnceLock};
use std::time::UNIX_EPOCH;
use tauri::{AppHandle, Emitter, Manager, WebviewUrl, WebviewWindowBuilder};

use crate::app::developer;
use crate::game::game_log::hide_tokens;
use crate::game::instances;

const OUTPUT_LINES: usize = 60;

#[derive(Serialize, Deserialize, Clone)]
#[serde(rename_all = "camelCase")]
pub struct CrashReport {
    pub instance_id: String,
    pub instance_name: String,
    pub exit_code: i32,
    pub crash_report_path: Option<String>,
    pub crash_report_excerpt: Option<String>,
    pub log_path: Option<String>,
    pub log_tail: String,
}

impl CrashReport {
    fn includes(&self, path: &str) -> bool {
        [&self.crash_report_path, &self.log_path]
            .into_iter()
            .any(|known| known.as_deref() == Some(path))
    }
}

static LATEST: OnceLock<Mutex<Option<CrashReport>>> = OnceLock::new();

fn cell() -> &'static Mutex<Option<CrashReport>> {
    LATEST.get_or_init(|| Mutex::new(None))
}

fn written_since(path: &Path, started_at: i64) -> bool {
    std::fs::metadata(path)
        .and_then(|metadata| metadata.modified())
        .ok()
        .and_then(|modified| modified.duration_since(UNIX_EPOCH).ok())
        .is_some_and(|age| age.as_secs() as i64 >= started_at)
}

fn newest_crash_report_file(game_dir: &Path, started_at: i64) -> Option<PathBuf> {
    let dir = game_dir.join("crash-reports");
    let entries = std::fs::read_dir(&dir).ok()?;
    entries
        .filter_map(|e| e.ok())
        .filter(|e| e.path().extension().and_then(|x| x.to_str()) == Some("txt"))
        .filter(|e| written_since(&e.path(), started_at))
        .max_by_key(|e| e.metadata().and_then(|m| m.modified()).ok())
        .map(|e| e.path())
}

fn read_tail(path: &Path, max_bytes: usize) -> Option<String> {
    let bytes = std::fs::read(path).ok()?;
    let start = bytes.len().saturating_sub(max_bytes);
    Some(hide_tokens(&String::from_utf8_lossy(&bytes[start..])))
}

pub fn handle_unexpected_exit(
    app: &AppHandle,
    instance_id: &str,
    instance_name: &str,
    exit_code: i32,
    started_at: i64,
) {
    let game_dir = instances::instance_game_dir(instance_id);
    let crash_path = newest_crash_report_file(&game_dir, started_at);
    let crash_report_excerpt = crash_path.as_deref().and_then(|p| read_tail(p, 6000));
    let log_path = game_dir.join("logs").join("latest.log");
    let has_log = written_since(&log_path, started_at);
    let log_tail = Some(developer::recent_game_output(
        instance_id,
        started_at,
        OUTPUT_LINES,
    ))
    .filter(|output| !output.is_empty())
    .or_else(|| read_tail(&log_path, 6000).filter(|_| has_log))
    .unwrap_or_default();

    let report = CrashReport {
        instance_id: instance_id.to_string(),
        instance_name: instance_name.to_string(),
        exit_code,
        crash_report_path: crash_path.map(|p| p.to_string_lossy().to_string()),
        crash_report_excerpt,
        log_path: has_log.then(|| log_path.to_string_lossy().to_string()),
        log_tail,
    };

    *cell().lock().unwrap() = Some(report);
    open_or_notify_window(app);
}

fn open_or_notify_window(app: &AppHandle) {
    const LABEL: &str = "crash";

    if let Some(window) = app.get_webview_window(LABEL) {
        let _ = window.emit("crash-report-updated", ());
        let _ = window.set_focus();
        return;
    }

    let _ = WebviewWindowBuilder::new(app, LABEL, WebviewUrl::App("index.html".into()))
        .title("Nightverix Client — Fallo inesperado")
        .inner_size(660.0, 620.0)
        .min_inner_size(520.0, 500.0)
        .center()
        .focused(true)
        .build();
}

#[tauri::command]
pub fn get_latest_crash_report() -> Option<CrashReport> {
    cell().lock().unwrap().clone()
}

#[tauri::command]
pub fn dismiss_crash_report(app: AppHandle) {
    *cell().lock().unwrap() = None;
    if let Some(window) = app.get_webview_window("crash") {
        let _ = window.close();
    }
}

#[tauri::command]
pub fn open_crash_file(app: AppHandle, path: String) -> Result<(), String> {
    use tauri_plugin_opener::OpenerExt;
    let belongs_to_report = cell()
        .lock()
        .unwrap()
        .as_ref()
        .is_some_and(|report| report.includes(&path));
    if !belongs_to_report {
        return Err("El archivo no pertenece al último informe de fallo.".to_string());
    }
    app.opener()
        .open_path(&path, None::<&str>)
        .map_err(|e| format!("No se pudo abrir el archivo: {e}"))
}
