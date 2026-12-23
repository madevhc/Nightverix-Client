use serde_json::json;
use tauri::{AppHandle, Emitter};

use crate::app::developer;

/// Minecraft 1.8.9 y anteriores escriben el token de la sesión en su registro.
pub fn hide_tokens(text: &str) -> String {
    const TOKEN_START: &str = "eyJ";
    let mut clean = String::with_capacity(text.len());
    let mut rest = text;
    while let Some(start) = rest.find(TOKEN_START) {
        let token = &rest[start..];
        let length = token
            .find(|c: char| !(c.is_ascii_alphanumeric() || "-_.".contains(c)))
            .unwrap_or(token.len());
        clean.push_str(&rest[..start]);
        clean.push_str(if length > 40 {
            "[token oculto]"
        } else {
            &token[..length]
        });
        rest = &token[length..];
    }
    clean + rest
}

pub fn publish_game_log(app: &AppHandle, instance_id: &str, line: &str) {
    let line = &hide_tokens(line);
    developer::record_game_log(instance_id, line);
    let _ = app.emit(
        "game-log",
        json!({ "instanceId": instance_id, "line": line }),
    );
}

pub enum GameLogEvent {
    ConnectedToServer(String),
    StartedSingleplayer,
    BackToMenu,
}

pub fn interpret_log_line(line: &str) -> Option<GameLogEvent> {
    if let Some(idx) = line.find("Connecting to ") {
        let rest = &line[idx + "Connecting to ".len()..];
        let host = rest.split(',').next().unwrap_or("").trim();
        if !host.is_empty() {
            return Some(GameLogEvent::ConnectedToServer(host.to_string()));
        }
    }
    if line.contains("Starting integrated minecraft server version") {
        return Some(GameLogEvent::StartedSingleplayer);
    }
    if line.contains("Stopping worker threads") {
        return Some(GameLogEvent::BackToMenu);
    }
    None
}

#[cfg(test)]
mod log_event_tests {
    use super::*;

    #[test]
    fn detecta_conexion_a_servidor_vanilla() {
        let line = "[12:34:56] [Client thread/INFO]: Connecting to play.hypixel.net, 25565";
        match interpret_log_line(line) {
            Some(GameLogEvent::ConnectedToServer(host)) => assert_eq!(host, "play.hypixel.net"),
            _ => panic!("no detectó la conexión al servidor"),
        }
    }

    #[test]
    fn detecta_conexion_con_formato_de_log4j_completo() {
        let line = "[27May2021 12:34:56.789] [Client thread/INFO] [net.minecraft.client.gui.screens.ConnectScreen/]: Connecting to 192.168.1.5, 25565";
        match interpret_log_line(line) {
            Some(GameLogEvent::ConnectedToServer(host)) => assert_eq!(host, "192.168.1.5"),
            _ => panic!("no detectó la conexión al servidor"),
        }
    }

    #[test]
    fn detecta_mundo_propio() {
        let line = "[Server thread/INFO]: Starting integrated minecraft server version 1.21.1";
        assert!(matches!(
            interpret_log_line(line),
            Some(GameLogEvent::StartedSingleplayer)
        ));
    }

    #[test]
    fn detecta_vuelta_al_menu() {
        let line = "[Server thread/INFO]: Stopping worker threads";
        assert!(matches!(
            interpret_log_line(line),
            Some(GameLogEvent::BackToMenu)
        ));
    }

    #[test]
    fn oculta_el_token_de_la_sesion() {
        let token = format!("eyJ{}.{}", "a1B2".repeat(20), "c-3_".repeat(20));
        let line = format!("(Session ID is token:{token}:1234)");
        assert_eq!(
            hide_tokens(&line),
            "(Session ID is token:[token oculto]:1234)"
        );
        assert_eq!(hide_tokens("eyJ corto y normal"), "eyJ corto y normal");
    }

    #[test]
    fn ignora_lineas_sin_relacion() {
        let line = "[Render thread/INFO]: Loaded 7 recipes";
        assert!(interpret_log_line(line).is_none());
    }
}
