import { invoke } from "@tauri-apps/api/core";
import { listen } from "@tauri-apps/api/event";
import { RunningInstanceInfo } from "./instances";

export interface DeveloperLogEntry {
  timestamp: number;
  level: "info" | "warn" | "error";
  source: string;
  message: string;
}

export interface DeveloperSnapshot {
  appVersion: string;
  logs: DeveloperLogEntry[];
  runningInstances: RunningInstanceInfo[];
}

export interface DeveloperCommandResult {
  output: string;
  level: "info" | "warn" | "error";
}

export async function openDeveloperWindow(): Promise<void> {
  return invoke<void>("open_developer_window");
}

export async function getDeveloperSnapshot(): Promise<DeveloperSnapshot> {
  return invoke<DeveloperSnapshot>("get_developer_snapshot");
}

export async function recordDeveloperClientLog(
  level: "warn" | "error",
  message: string,
): Promise<void> {
  return invoke<void>("record_developer_client_log", { level, message });
}

export async function runDeveloperCommand(command: string): Promise<DeveloperCommandResult> {
  return invoke<DeveloperCommandResult>("run_developer_command", { command });
}

export async function exportDeveloperReport(): Promise<string> {
  return invoke<string>("export_developer_report");
}

export async function openDeveloperReport(path: string): Promise<void> {
  return invoke<void>("open_developer_report", { path });
}

export function onDeveloperResetOnboarding(callback: () => void) {
  return listen<void>("developer-reset-onboarding", () => callback());
}
