mod account;
mod app;
mod content;
mod game;
mod integrity;
mod loaders;
mod minecraft;

use tauri::menu::{Menu, MenuItem, PredefinedMenuItem};
use tauri::tray::TrayIconBuilder;
use tauri::{Emitter, Manager};

fn show_main_window(app: &tauri::AppHandle) {
    if let Some(window) = app.get_webview_window("main") {
        let _ = window.show();
        let _ = window.unminimize();
        let _ = window.set_focus();
    }
}

#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
    integrity::require_marker_or_exit();

    std::thread::spawn(|| {
        for instance in game::instances::list_instances() {
            game::default_servers::ensure_default_servers(&game::instances::instance_game_dir(
                &instance.id,
            ));
        }
    });

    app::discord::start();

    tauri::Builder::default()
        .plugin(tauri_plugin_updater::Builder::new().build())
        .manage(app::distribution::UpdateState::default())
        .plugin(tauri_plugin_os::init())
        .plugin(tauri_plugin_opener::init())
        .plugin(tauri_plugin_clipboard_manager::init())
        .plugin(tauri_plugin_dialog::init())
        .setup(|app| {
            let show = MenuItem::with_id(app, "tray-show", "Abrir Nightverix", true, None::<&str>)?;
            let home = MenuItem::with_id(app, "tray-nav-home", "Inicio", true, None::<&str>)?;
            let library =
                MenuItem::with_id(app, "tray-nav-library", "Biblioteca", true, None::<&str>)?;
            let instances =
                MenuItem::with_id(app, "tray-nav-instances", "Instancias", true, None::<&str>)?;
            let mods = MenuItem::with_id(app, "tray-nav-mods", "Mods", true, None::<&str>)?;
            let account = MenuItem::with_id(app, "tray-nav-account", "Cuenta", true, None::<&str>)?;
            let settings =
                MenuItem::with_id(app, "tray-nav-settings", "Ajustes", true, None::<&str>)?;
            let credits =
                MenuItem::with_id(app, "tray-nav-credits", "Créditos", true, None::<&str>)?;
            let quit =
                MenuItem::with_id(app, "tray-quit", "Salir de Nightverix", true, None::<&str>)?;
            let separator_a = PredefinedMenuItem::separator(app)?;
            let separator_b = PredefinedMenuItem::separator(app)?;
            let separator_c = PredefinedMenuItem::separator(app)?;
            let menu = Menu::with_items(
                app,
                &[
                    &show,
                    &separator_a,
                    &home,
                    &library,
                    &instances,
                    &mods,
                    &account,
                    &separator_b,
                    &settings,
                    &credits,
                    &separator_c,
                    &quit,
                ],
            )?;

            let mut tray = TrayIconBuilder::with_id("nightverix")
                .menu(&menu)
                .tooltip("Nightverix Client")
                .show_menu_on_left_click(false)
                .on_menu_event(|app, event| {
                    let id = event.id().as_ref();
                    if id == "tray-quit" {
                        app.exit(0);
                        return;
                    }
                    if id == "tray-show" {
                        show_main_window(app);
                        return;
                    }
                    let route = match id {
                        "tray-nav-home" => Some("/"),
                        "tray-nav-library" => Some("/library"),
                        "tray-nav-instances" => Some("/instances"),
                        "tray-nav-mods" => Some("/mods"),
                        "tray-nav-account" => Some("/account"),
                        "tray-nav-settings" => Some("/settings"),
                        "tray-nav-credits" => Some("/credits"),
                        _ => None,
                    };
                    if let Some(route) = route {
                        show_main_window(app);
                        let _ = app.emit("tray-navigate", route);
                    }
                });
            if let Some(icon) = app.default_window_icon().cloned() {
                tray = tray.icon(icon);
            }
            tray.build(app)?;
            Ok(())
        })
        .on_window_event(|window, event| {
            if window.label() == "main"
                && matches!(event, tauri::WindowEvent::CloseRequested { .. })
            {
                if let tauri::WindowEvent::CloseRequested { api, .. } = event {
                    api.prevent_close();
                    let _ = window.hide();
                }
            }
        })
        .invoke_handler(tauri::generate_handler![
            app::distribution::get_launcher_news,
            app::distribution::check_launcher_update,
            app::distribution::install_launcher_update,
            app::commands::get_system_info,
            app::commands::get_app_version,
            app::commands::quit_application,
            account::auth::start_device_login,
            account::auth::poll_device_login,
            account::auth::list_accounts,
            account::auth::get_active_account,
            account::auth::set_active_account,
            account::auth::remove_account,
            account::auth::logout_account,
            content::packs::inspect_instance_pack,
            content::packs::import_instance_pack,
            content::packs::export_instance_pack,
            game::instances::list_instances,
            game::instances::create_instance,
            game::instances::delete_instance,
            game::instances::open_instance_folder,
            game::manifest::get_version_manifest,
            game::install::download_instance,
            game::launch::launch_instance,
            game::process::list_running_instances,
            game::process::get_instance_stats,
            content::mods::list_installed_mods,
            content::mods::install_mod,
            content::mods::remove_mod,
            content::curseforge::search_curseforge_mods,
            content::curseforge::get_curseforge_mods_by_ids,
            content::curseforge::install_curseforge_mod,
            loaders::fabric::get_fabric_loader_versions,
            loaders::forge::get_forge_versions,
            game::java_runtime::install_java,
            app::settings::get_offline_username,
            app::settings::set_offline_username,
            app::settings::get_performance_settings,
            app::settings::set_performance_settings,
            app::settings::get_app_settings,
            app::settings::set_app_settings,
            app::settings::get_data_directory,
            app::settings::get_storage_usage,
            app::settings::open_data_directory,
            app::settings::clean_cache_directory,
            app::settings::clean_logs_directory,
            account::local_skins::get_local_skin_instances,
            account::local_skins::set_local_skin_instance,
            account::skins::get_skin_info,
            account::skins::set_skin_variant,
            account::skins::upload_skin,
            account::skins::reset_skin,
            account::skins::set_active_cape,
            account::skins::hide_cape,
            account::skin_library::list_saved_skins,
            account::skin_library::add_skin_to_library_from_file,
            account::skin_library::add_current_skin_to_library,
            account::skin_library::wear_saved_skin,
            account::skin_library::rename_saved_skin,
            account::skin_library::delete_saved_skin,
            app::discord::get_discord_presence_enabled,
            app::discord::set_discord_presence_enabled,
            game::crash::get_latest_crash_report,
            game::crash::dismiss_crash_report,
            game::crash::open_crash_file,
            app::developer::open_developer_window,
            app::developer::get_developer_snapshot,
            app::developer::record_developer_client_log,
            app::developer::run_developer_command,
            app::developer::export_developer_report,
            app::developer::open_developer_report,
        ])
        .build(tauri::generate_context!())
        .expect("error al preparar la aplicación de Tauri")
        .run(|app, event| {
            if let tauri::RunEvent::WindowEvent {
                label,
                event: tauri::WindowEvent::CloseRequested { api, .. },
                ..
            } = event
            {
                if label == "developer" {
                    api.prevent_close();
                    if let Some(window) = app.get_webview_window("developer") {
                        let _ = window.hide();
                    }
                } else if label == "main" {
                    app.exit(0);
                }
            }
        });
}
