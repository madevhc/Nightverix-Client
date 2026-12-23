use discord_rich_presence::{activity, DiscordIpc, DiscordIpcClient};
use serde::{Deserialize, Serialize};
use std::path::PathBuf;
use std::sync::mpsc::{channel, Receiver, RecvTimeoutError, Sender};
use std::sync::OnceLock;
use std::time::Duration;

use crate::app::platform::now_unix;
use crate::app::storage;

const DISCORD_CLIENT_ID: &str = "1545798583566078082";

#[derive(Serialize, Deserialize, Clone)]
#[serde(rename_all = "camelCase")]
struct DiscordSettings {
    enabled: bool,
}

impl Default for DiscordSettings {
    fn default() -> Self {
        Self { enabled: true }
    }
}

fn settings_path() -> PathBuf {
    storage::app_data_dir().join("discord_presence.json")
}

fn load_settings() -> DiscordSettings {
    storage::read_json(&settings_path()).unwrap_or_default()
}

fn save_settings(settings: &DiscordSettings) -> Result<(), String> {
    storage::write_json(&settings_path(), settings).map_err(|e| e.to_string())
}

enum Command {
    Refresh,
    SetIdle,
    SetLaunching {
        instance_name: String,
        started_at_unix: i64,
    },
    SetInMenu {
        instance_name: String,
        started_at_unix: i64,
    },
    SetSingleplayer {
        instance_name: String,
        started_at_unix: i64,
    },
    SetOnServer {
        instance_name: String,
        server: String,
        started_at_unix: i64,
    },
    SetEnabled(bool),
}

#[derive(Clone)]
enum DesiredActivity {
    Idle {
        since_unix: i64,
    },
    Launching {
        instance_name: String,
        started_at_unix: i64,
    },
    InMenu {
        instance_name: String,
        started_at_unix: i64,
    },
    Singleplayer {
        instance_name: String,
        started_at_unix: i64,
    },
    OnServer {
        instance_name: String,
        server: String,
        started_at_unix: i64,
    },
}

static SENDER: OnceLock<Sender<Command>> = OnceLock::new();

fn send(command: Command) {
    if let Some(tx) = SENDER.get() {
        let _ = tx.send(command);
    }
}

pub fn start() {
    let (tx, rx) = channel::<Command>();
    let _ = SENDER.set(tx);

    let enabled = load_settings().enabled;
    let launcher_started_at = now_unix();

    std::thread::spawn(move || worker_loop(rx, enabled, launcher_started_at));
}

fn worker_loop(rx: Receiver<Command>, mut enabled: bool, launcher_started_at: i64) {
    let mut client: Option<DiscordIpcClient> = None;
    let mut desired = DesiredActivity::Idle {
        since_unix: launcher_started_at,
    };

    loop {
        match rx.recv_timeout(Duration::from_secs(5)) {
            Ok(Command::Refresh) => apply(&mut client, enabled, &desired),
            Ok(Command::SetIdle) => {
                desired = DesiredActivity::Idle {
                    since_unix: launcher_started_at,
                };
                apply(&mut client, enabled, &desired);
            }
            Ok(Command::SetLaunching {
                instance_name,
                started_at_unix,
            }) => {
                desired = DesiredActivity::Launching {
                    instance_name,
                    started_at_unix,
                };
                apply(&mut client, enabled, &desired);
            }
            Ok(Command::SetInMenu {
                instance_name,
                started_at_unix,
            }) => {
                desired = DesiredActivity::InMenu {
                    instance_name,
                    started_at_unix,
                };
                apply(&mut client, enabled, &desired);
            }
            Ok(Command::SetSingleplayer {
                instance_name,
                started_at_unix,
            }) => {
                desired = DesiredActivity::Singleplayer {
                    instance_name,
                    started_at_unix,
                };
                apply(&mut client, enabled, &desired);
            }
            Ok(Command::SetOnServer {
                instance_name,
                server,
                started_at_unix,
            }) => {
                desired = DesiredActivity::OnServer {
                    instance_name,
                    server,
                    started_at_unix,
                };
                apply(&mut client, enabled, &desired);
            }
            Ok(Command::SetEnabled(next)) => {
                enabled = next;
                if enabled {
                    apply(&mut client, enabled, &desired);
                } else if let Some(active) = client.as_mut() {
                    let _ = active.clear_activity();
                    let _ = active.close();
                    client = None;
                }
            }
            Err(RecvTimeoutError::Timeout) => {
                if enabled && client.is_none() {
                    apply(&mut client, enabled, &desired);
                }
            }
            Err(RecvTimeoutError::Disconnected) => break,
        }
    }
}

fn apply(client: &mut Option<DiscordIpcClient>, enabled: bool, desired: &DesiredActivity) {
    if !enabled {
        return;
    }

    if client.is_none() {
        let mut new_client = DiscordIpcClient::new(DISCORD_CLIENT_ID);
        if new_client.connect().is_err() {
            return;
        }
        *client = Some(new_client);
    }

    let Some(active) = client.as_mut() else {
        return;
    };
    let app_settings = crate::app::settings::load_app_settings();

    let assets = activity::Assets::new()
        .large_image("nightverix-icon")
        .large_text("Nightverix Client");

    let payload = match desired {
        DesiredActivity::Idle { since_unix } => with_optional_timestamp(
            activity::Activity::new()
                .details("En el launcher")
                .state("Explorando instancias")
                .assets(assets),
            *since_unix,
            app_settings.discord_show_time,
        ),
        DesiredActivity::Launching {
            instance_name,
            started_at_unix,
        } => with_optional_timestamp(
            activity::Activity::new()
                .details("Jugando Minecraft")
                .state(format!("Iniciando {instance_name}…"))
                .assets(assets),
            *started_at_unix,
            app_settings.discord_show_time,
        ),
        DesiredActivity::InMenu {
            instance_name,
            started_at_unix,
        } => with_optional_timestamp(
            activity::Activity::new()
                .details("Jugando Minecraft")
                .state(format!("{instance_name} — Menú principal"))
                .assets(assets),
            *started_at_unix,
            app_settings.discord_show_time,
        ),
        DesiredActivity::Singleplayer {
            instance_name,
            started_at_unix,
        } => with_optional_timestamp(
            activity::Activity::new()
                .details("Jugando Minecraft")
                .state(format!("{instance_name} — Mundo privado"))
                .assets(assets),
            *started_at_unix,
            app_settings.discord_show_time,
        ),
        DesiredActivity::OnServer {
            instance_name,
            server,
            started_at_unix,
        } => {
            let server_label = if app_settings.discord_show_server && !app_settings.streamer_mode {
                server.as_str()
            } else {
                "En un servidor"
            };
            let mut act = activity::Activity::new()
                .details("Jugando Minecraft")
                .state(format!("{instance_name} — {server_label}"))
                .assets(assets);
            if app_settings.discord_show_time {
                act = act.timestamps(activity::Timestamps::new().start(*started_at_unix * 1000));
            }
            act
        }
    };

    if active.set_activity(payload).is_err() {
        *client = None;
    }
}

fn with_optional_timestamp(
    mut activity: activity::Activity<'_>,
    started_at_unix: i64,
    enabled: bool,
) -> activity::Activity<'_> {
    if enabled {
        activity = activity.timestamps(activity::Timestamps::new().start(started_at_unix * 1000));
    }
    activity
}

pub fn set_launching(instance_name: &str, started_at_unix: i64) {
    send(Command::SetLaunching {
        instance_name: instance_name.to_string(),
        started_at_unix,
    });
}

pub fn set_in_menu(instance_name: &str, started_at_unix: i64) {
    send(Command::SetInMenu {
        instance_name: instance_name.to_string(),
        started_at_unix,
    });
}

pub fn set_singleplayer(instance_name: &str, started_at_unix: i64) {
    send(Command::SetSingleplayer {
        instance_name: instance_name.to_string(),
        started_at_unix,
    });
}

pub fn set_on_server(instance_name: &str, server: &str, started_at_unix: i64) {
    send(Command::SetOnServer {
        instance_name: instance_name.to_string(),
        server: server.to_string(),
        started_at_unix,
    });
}

pub fn set_idle() {
    send(Command::SetIdle);
}

pub fn refresh_activity() {
    send(Command::Refresh);
}

#[tauri::command]
pub fn get_discord_presence_enabled() -> bool {
    load_settings().enabled
}

#[tauri::command]
pub fn set_discord_presence_enabled(enabled: bool) -> Result<(), String> {
    save_settings(&DiscordSettings { enabled })?;
    send(Command::SetEnabled(enabled));
    Ok(())
}
