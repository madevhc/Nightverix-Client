use serde::de::DeserializeOwned;
use serde_json::json;
use std::collections::{HashMap, HashSet};
use std::path::Path;
use std::process::Stdio;
use tauri::{AppHandle, Emitter};
use tokio::io::{AsyncBufReadExt, AsyncRead, BufReader};
use tokio::process::{Child, Command};

use crate::account::{auth, local_skins};
use crate::app::platform::{hide_console, now_unix};
use crate::app::settings::{self, GameWindowSettings, PerformanceSettings};
use crate::app::{discord, storage};
use crate::content::packs;
use crate::game::arguments::{
    classpath_separator, collect_arg, jvm_preset_args, offline_uuid, replace_classpath, substitute,
    to_dashed_uuid,
};
use crate::game::crash;
use crate::game::game_log::{interpret_log_line, publish_game_log, GameLogEvent};
use crate::game::instances::{self, Instance};
use crate::game::java::{find_java, JavaRange};
use crate::game::paths::{assets_dir, libraries_dir, natives_dir, versions_dir};
use crate::game::process::{running_registry, RunningInstance};
use crate::loaders::{fabric, forge, runtime};
use crate::minecraft::loader_version::LoaderVersionJson;
use crate::minecraft::vanilla::{rules_allow, ArgumentsSection, LibraryEntry, VersionDetail};

const RUNTIME_MAIN_CLASS: &str = "net.nightverix.runtime.NightverixBootstrap";
const LOCAL_PROFILE_NOTICE: &str =
    "[nightverix] sin cuenta de Microsoft activa: lanzando con perfil local \
     (sin autenticar; los servidores con autenticación de Microsoft requieren una cuenta).";

type LaunchVariables = HashMap<&'static str, String>;

struct PlayerSession {
    username: String,
    uuid: String,
    access_token: String,
    user_type: &'static str,
}

impl PlayerSession {
    fn is_local(&self) -> bool {
        self.user_type == "legacy"
    }
}

struct LoaderSetup {
    main_class: String,
    libraries: Vec<String>,
    arguments: Option<ArgumentsSection>,
}

struct LaunchCommand {
    jvm_args: Vec<String>,
    main_class: String,
    game_args: Vec<String>,
}

#[tauri::command]
pub async fn launch_instance(
    app: AppHandle,
    instance_id: String,
    use_nightverix_ui: bool,
    use_nightverix_runtime: bool,
) -> Result<(), String> {
    let _transfer_guard = packs::hold(&instance_id)?;
    let instance = instances::get_instance(&instance_id)?;
    if !instance.installed {
        return Err("Esta instancia todavía no se ha descargado.".to_string());
    }

    let use_runtime =
        use_nightverix_runtime && runtime::supported(&instance.loader, &instance.version_id);
    let use_ui = !use_runtime
        && use_nightverix_ui
        && fabric::nightverix_ui_supported(&instance.loader, &instance.version_id);
    prepare_nightverix_ui(&app, &instance_id, use_ui).await?;

    let session = resolve_session(&app, &instance_id).await?;
    let detail: VersionDetail = read_version_json(
        &instance.version_id,
        "Faltan archivos de la versión. Vuelve a descargar la instancia.",
        "No se pudo interpretar el JSON de la versión",
    )?;
    let required_java = detail.required_java();
    let java_bin = find_java(match instance.loader.as_str() {
        "forge" | "neoforge" => JavaRange::only(required_java),
        _ => JavaRange::at_least(required_java),
    })?;

    let loader = resolve_loader(&instance, &detail)?;
    let classpath = build_classpath(&instance.version_id, &detail, &loader);
    let game_dir = instances::instance_game_dir(&instance_id);
    local_skins::sync(&game_dir, &session.username, session.is_local())?;

    let window = settings::load_app_settings().window;
    let variables = launch_variables(
        &instance.version_id,
        &detail,
        session,
        &game_dir,
        &classpath,
        &window,
    );
    let mut launch = build_command(&instance.version_id, &detail, loader, &variables, &window);
    if use_runtime {
        apply_nightverix_runtime(&app, &instance, &detail, classpath, &mut launch)?;
    }

    publish_game_log(
        &app,
        &instance_id,
        &format!("[nightverix] lanzando: {java_bin} ..."),
    );
    let child = spawn_game(&java_bin, &launch, &game_dir)?;
    supervise_game(app, instance, child);
    Ok(())
}

async fn prepare_nightverix_ui(
    app: &AppHandle,
    instance_id: &str,
    enabled: bool,
) -> Result<(), String> {
    fabric::sync_nightverix_ui_mod(app, instance_id, enabled);
    if enabled {
        fabric::ensure_fabric_api(&reqwest::Client::new(), instance_id).await?;
    }
    Ok(())
}

async fn resolve_session(app: &AppHandle, instance_id: &str) -> Result<PlayerSession, String> {
    if let Some(active) = auth::get_active_account() {
        let account = auth::ensure_fresh_account(&active.id).await?;
        return Ok(PlayerSession {
            username: account.username,
            uuid: account.mc_uuid,
            access_token: account.mc_access_token,
            user_type: "msa",
        });
    }

    publish_game_log(app, instance_id, LOCAL_PROFILE_NOTICE);
    let username = settings::get_offline_username()?;
    Ok(PlayerSession {
        uuid: offline_uuid(&username),
        username,
        access_token: "0".to_string(),
        user_type: "legacy",
    })
}

fn read_version_json<T: DeserializeOwned>(
    version_id: &str,
    missing_message: &str,
    invalid_message: &str,
) -> Result<T, String> {
    let path = versions_dir()
        .join(version_id)
        .join(format!("{version_id}.json"));
    let json = std::fs::read_to_string(path).map_err(|_| missing_message.to_string())?;
    serde_json::from_str(&json).map_err(|e| format!("{invalid_message}: {e}"))
}

fn library_path(relative_path: impl AsRef<Path>) -> String {
    libraries_dir()
        .join(relative_path)
        .to_string_lossy()
        .to_string()
}

fn library_paths(libraries: &[LibraryEntry]) -> Vec<String> {
    libraries
        .iter()
        .filter(|library| rules_allow(&library.rules))
        .filter_map(LibraryEntry::artifact)
        .map(|(_, relative_path)| library_path(relative_path))
        .collect()
}

fn resolve_loader(instance: &Instance, detail: &VersionDetail) -> Result<LoaderSetup, String> {
    match instance.loader.as_str() {
        "fabric" => {
            let cache = fabric::load_cache(&instance.id)?;
            Ok(LoaderSetup {
                main_class: cache.main_class,
                libraries: cache.library_paths.iter().map(library_path).collect(),
                arguments: None,
            })
        }
        "forge" | "neoforge" => {
            let cache = forge::load_cache(&instance.id)?;
            let version: LoaderVersionJson = read_version_json(
                &cache.effective_version_id,
                "Faltan archivos de Forge/NeoForge. Vuelve a descargar la instancia.",
                "No se pudo interpretar el version.json de Forge/NeoForge",
            )?;
            Ok(LoaderSetup {
                libraries: library_paths(&version.libraries),
                main_class: version.main_class,
                arguments: version.arguments,
            })
        }
        _ => Ok(LoaderSetup {
            main_class: detail.main_class.clone(),
            libraries: Vec::new(),
            arguments: None,
        }),
    }
}

fn build_classpath(version_id: &str, detail: &VersionDetail, loader: &LoaderSetup) -> String {
    let mut entries = library_paths(&detail.libraries);
    entries.extend(loader.libraries.iter().cloned());
    let client_jar = versions_dir()
        .join(version_id)
        .join(format!("{version_id}.jar"));
    entries.push(client_jar.to_string_lossy().to_string());
    join_without_repeats(entries)
}

/// Algunos Forge no arrancan si una biblioteca que comparten con Minecraft aparece dos veces.
fn join_without_repeats(mut entries: Vec<String>) -> String {
    let mut seen = HashSet::new();
    entries.retain(|entry| seen.insert(entry.clone()));
    entries.join(classpath_separator())
}

fn launch_variables(
    version_id: &str,
    detail: &VersionDetail,
    session: PlayerSession,
    game_dir: &Path,
    classpath: &str,
    window: &GameWindowSettings,
) -> LaunchVariables {
    let path_string = |path: &Path| path.to_string_lossy().to_string();
    HashMap::from([
        ("auth_player_name", session.username),
        ("version_name", detail.id.clone()),
        ("game_directory", path_string(game_dir)),
        ("assets_root", path_string(&assets_dir())),
        ("assets_index_name", detail.asset_index.id.clone()),
        ("auth_uuid", to_dashed_uuid(&session.uuid)),
        ("auth_access_token", session.access_token),
        ("auth_xuid", String::new()),
        ("clientid", auth::MS_CLIENT_ID.to_string()),
        ("user_type", session.user_type.to_string()),
        ("user_properties", "{}".to_string()),
        ("version_type", detail.kind.clone()),
        ("natives_directory", path_string(&natives_dir(version_id))),
        ("launcher_name", "Nightverix Client".to_string()),
        ("launcher_version", env!("CARGO_PKG_VERSION").to_string()),
        ("classpath", classpath.to_string()),
        ("library_directory", path_string(&libraries_dir())),
        ("classpath_separator", classpath_separator().to_string()),
        ("module_path", String::new()),
        ("resolution_width", window.width.to_string()),
        ("resolution_height", window.height.to_string()),
    ])
}

fn base_jvm_args(performance: &PerformanceSettings, natives_path: &Path) -> Vec<String> {
    let total_cores = std::thread::available_parallelism()
        .map(|cores| cores.get())
        .unwrap_or(1);
    let requested_cores = total_cores as f64 * performance.cpu_percent as f64 / 100.0;
    let active_cores = (requested_cores.round() as usize).max(1);
    let initial_ram_mb = performance.ram_min_mb.min(performance.ram_mb).max(512);

    let mut args = vec![
        format!("-Xmx{}M", performance.ram_mb),
        format!("-Xms{initial_ram_mb}M"),
        format!("-XX:ActiveProcessorCount={active_cores}"),
        format!("-Djava.library.path={}", natives_path.to_string_lossy()),
    ];
    args.extend(
        jvm_preset_args(&performance.jvm_preset)
            .iter()
            .map(|arg| arg.to_string()),
    );
    args.extend(
        performance
            .custom_jvm_args
            .split_whitespace()
            .map(str::to_string),
    );
    args
}

fn append_arguments(
    arguments: &ArgumentsSection,
    variables: &LaunchVariables,
    launch: &mut LaunchCommand,
) {
    for arg in &arguments.jvm {
        collect_arg(arg, variables, &mut launch.jvm_args);
    }
    for arg in &arguments.game {
        collect_arg(arg, variables, &mut launch.game_args);
    }
}

fn build_command(
    version_id: &str,
    detail: &VersionDetail,
    loader: LoaderSetup,
    variables: &LaunchVariables,
    window: &GameWindowSettings,
) -> LaunchCommand {
    let mut launch = LaunchCommand {
        jvm_args: base_jvm_args(&settings::load(), &natives_dir(version_id)),
        main_class: loader.main_class,
        game_args: Vec::new(),
    };

    if let Some(arguments) = &detail.arguments {
        append_arguments(arguments, variables, &mut launch);
    } else if let Some(legacy) = &detail.minecraft_arguments {
        launch.game_args.extend(
            legacy
                .split_whitespace()
                .map(|token| substitute(token, variables)),
        );
    }

    let has_classpath = launch
        .jvm_args
        .iter()
        .any(|arg| arg == "-cp" || arg == "-classpath");
    if !has_classpath || detail.arguments.is_none() {
        launch.jvm_args.push("-cp".to_string());
        launch.jvm_args.push(variables["classpath"].clone());
    }

    if let Some(arguments) = &loader.arguments {
        append_arguments(arguments, variables, &mut launch);
    }
    append_window_args(window, &mut launch.game_args);
    launch
}

fn append_window_args(window: &GameWindowSettings, game_args: &mut Vec<String>) {
    if !game_args.iter().any(|arg| arg == "--width") {
        game_args.extend([
            "--width".to_string(),
            window.width.to_string(),
            "--height".to_string(),
            window.height.to_string(),
        ]);
    }
    if window.fullscreen && !game_args.iter().any(|arg| arg == "--fullscreen") {
        game_args.push("--fullscreen".to_string());
    }
}

fn apply_nightverix_runtime(
    app: &AppHandle,
    instance: &Instance,
    detail: &VersionDetail,
    vanilla_classpath: String,
    launch: &mut LaunchCommand,
) -> Result<(), String> {
    let runtime_jar = runtime::bootstrap_jar(app)?;
    publish_game_log(
        app,
        &instance.id,
        &format!(
            "[nightverix-runtime] interfaz activada para {} {}. JAR: {}",
            instance.loader,
            instance.version_id,
            runtime_jar.display()
        ),
    );
    if instance.loader != "vanilla" {
        let agent = runtime::agent_arg(&runtime_jar, &instance.loader, &instance.version_id);
        launch.jvm_args.insert(0, agent);
        return Ok(());
    }

    let runtime_cache = storage::app_data_dir().join("runtime-cache");
    replace_classpath(
        &mut launch.jvm_args,
        runtime_jar.to_string_lossy().to_string(),
    );
    launch.main_class = RUNTIME_MAIN_CLASS.to_string();

    let minecraft_args = std::mem::take(&mut launch.game_args);
    launch.game_args = vec![
        "--nightverix-version".to_string(),
        instance.version_id.clone(),
        "--nightverix-main".to_string(),
        detail.main_class.clone(),
        "--nightverix-classpath".to_string(),
        vanilla_classpath,
        "--nightverix-cache".to_string(),
        runtime_cache.to_string_lossy().to_string(),
        "--".to_string(),
    ];
    launch.game_args.extend(minecraft_args);
    Ok(())
}

fn spawn_game(java_bin: &str, launch: &LaunchCommand, game_dir: &Path) -> Result<Child, String> {
    let mut command = Command::new(java_bin);
    command
        .args(&launch.jvm_args)
        .arg(&launch.main_class)
        .args(&launch.game_args)
        .current_dir(game_dir)
        .stdout(Stdio::piped())
        .stderr(Stdio::piped());
    hide_console(command.as_std_mut());
    command
        .spawn()
        .map_err(|e| format!("No se pudo lanzar Java: {e}"))
}

fn supervise_game(app: AppHandle, instance: Instance, mut child: Child) {
    let started_at = now_unix();

    if let Some(pid) = child.id() {
        running_registry().lock().unwrap().insert(
            instance.id.clone(),
            RunningInstance {
                instance_id: instance.id.clone(),
                version_id: instance.version_id.clone(),
                pid,
                started_at,
            },
        );
        let _ = app.emit("instances-changed", ());
        discord::set_launching(&instance.name, started_at);
    }

    if let Some(stdout) = child.stdout.take() {
        let name = instance.name.clone();
        forward_output(&app, &instance.id, stdout, move |line| {
            update_presence(&name, line, started_at);
        });
    }
    if let Some(stderr) = child.stderr.take() {
        forward_output(&app, &instance.id, stderr, |_| {});
    }

    tokio::spawn(async move {
        let status = child.wait().await;
        let code = status.ok().and_then(|status| status.code()).unwrap_or(-1);
        handle_game_exit(&app, &instance, code, started_at);
    });
}

fn forward_output(
    app: &AppHandle,
    instance_id: &str,
    output: impl AsyncRead + Unpin + Send + 'static,
    on_line: impl Fn(&str) + Send + 'static,
) {
    let app = app.clone();
    let instance_id = instance_id.to_string();
    tokio::spawn(async move {
        let mut lines = BufReader::new(output).lines();
        while let Ok(Some(line)) = lines.next_line().await {
            on_line(&line);
            publish_game_log(&app, &instance_id, &line);
        }
    });
}

fn update_presence(instance_name: &str, line: &str, started_at: i64) {
    match interpret_log_line(line) {
        Some(GameLogEvent::ConnectedToServer(server)) => {
            discord::set_on_server(instance_name, &server, started_at)
        }
        Some(GameLogEvent::StartedSingleplayer) => {
            discord::set_singleplayer(instance_name, started_at)
        }
        Some(GameLogEvent::BackToMenu) => discord::set_in_menu(instance_name, started_at),
        None => {}
    }
}

fn handle_game_exit(app: &AppHandle, instance: &Instance, code: i32, started_at: i64) {
    let still_running = {
        let mut registry = running_registry().lock().unwrap();
        registry.remove(&instance.id);
        registry.values().next().cloned()
    };
    let _ = app.emit("instances-changed", ());
    let _ = app.emit(
        "game-exit",
        json!({ "instanceId": instance.id, "code": code }),
    );

    if code != 0 {
        crash::handle_unexpected_exit(app, &instance.id, &instance.name, code, started_at);
    }

    match still_running {
        Some(other) => {
            let name = instances::get_instance(&other.instance_id)
                .map(|instance| instance.name)
                .unwrap_or(other.instance_id);
            discord::set_launching(&name, other.started_at);
        }
        None => discord::set_idle(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn classpath_keeps_the_first_copy_of_each_library() {
        let entries = ["a.jar", "jna.jar", "b.jar", "jna.jar"].map(String::from);
        assert_eq!(
            join_without_repeats(entries.to_vec()),
            ["a.jar", "jna.jar", "b.jar"].join(classpath_separator())
        );
    }
}
