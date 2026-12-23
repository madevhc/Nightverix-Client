import { invoke } from "@tauri-apps/api/core";

export interface PerformanceSettings {
  profile: string;
  ramMb: number;
  ramMinMb?: number;
  cpuPercent: number;
  jvmPreset?: string;
  customJvmArgs?: string;
  customJavaPath?: string;
}

export interface GameWindowSettings {
  width: number;
  height: number;
  fullscreen: boolean;
  launcherBehavior: "keep_open" | "minimize" | "background" | "close";
}

export interface LauncherAppSettings {
  window: GameWindowSettings;
  concurrentDownloads: number;
  streamerMode: boolean;
  rememberSession: boolean;
  discordShowServer: boolean;
  discordShowTime: boolean;
  notifyOnDownload: boolean;
  notifyOnGameReady: boolean;
  autoOpenConsoleOnCrash: boolean;
  logLevel: "debug" | "info" | "warn";
}

export const APP_SETTINGS_CHANGED_EVENT = "nightverix:app-settings-changed";

export async function getAppSettings(): Promise<LauncherAppSettings> {
  return invoke<LauncherAppSettings>("get_app_settings");
}

export async function setAppSettings(settings: LauncherAppSettings): Promise<void> {
  await invoke<void>("set_app_settings", { settings });
  window.dispatchEvent(
    new CustomEvent<LauncherAppSettings>(APP_SETTINGS_CHANGED_EVENT, { detail: settings }),
  );
}

export function onAppSettingsChanged(
  callback: (settings: LauncherAppSettings) => void,
): () => void {
  const listener = (event: Event) => callback((event as CustomEvent<LauncherAppSettings>).detail);
  window.addEventListener(APP_SETTINGS_CHANGED_EVENT, listener);
  return () => window.removeEventListener(APP_SETTINGS_CHANGED_EVENT, listener);
}

export async function getOfflineUsername(): Promise<string> {
  return invoke<string>("get_offline_username");
}

export async function setOfflineUsername(username: string): Promise<string> {
  return invoke<string>("set_offline_username", { username });
}

export async function getPerformanceSettings(): Promise<PerformanceSettings> {
  return invoke<PerformanceSettings>("get_performance_settings");
}

export async function setPerformanceSettings(
  profile: string,
  ramMb: number,
  cpuPercent: number,
  ramMinMb?: number,
  jvmPreset?: string,
  customJvmArgs?: string,
  customJavaPath?: string,
): Promise<void> {
  return invoke<void>("set_performance_settings", {
    profile,
    ramMb,
    cpuPercent,
    ramMinMb,
    jvmPreset,
    customJvmArgs,
    customJavaPath,
  });
}
