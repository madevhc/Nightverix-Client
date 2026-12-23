import { invoke } from "@tauri-apps/api/core";

export interface SystemInfo {
  os: string;
  arch: string;
  appVersion: string;
  cpuCores: number;
  totalMemoryMb: number;
}

export async function getSystemInfo(): Promise<SystemInfo> {
  return invoke<SystemInfo>("get_system_info");
}

export async function getAppVersion(): Promise<string> {
  return invoke<string>("get_app_version");
}
