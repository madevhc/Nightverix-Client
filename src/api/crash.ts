import { invoke } from "@tauri-apps/api/core";
import { listen } from "@tauri-apps/api/event";

export interface CrashReport {
  instanceId: string;
  instanceName: string;
  exitCode: number;
  crashReportPath: string | null;
  crashReportExcerpt: string | null;
  logPath: string | null;
  logTail: string;
}

export async function getLatestCrashReport(): Promise<CrashReport | null> {
  return invoke<CrashReport | null>("get_latest_crash_report");
}

export async function dismissCrashReport(): Promise<void> {
  return invoke<void>("dismiss_crash_report");
}

export async function openCrashFile(path: string): Promise<void> {
  return invoke<void>("open_crash_file", { path });
}

export function onCrashReportUpdated(callback: () => void) {
  return listen<void>("crash-report-updated", () => callback());
}
