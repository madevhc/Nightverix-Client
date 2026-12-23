import { invoke } from "@tauri-apps/api/core";

export async function getDataDirectory(): Promise<string> {
  return invoke<string>("get_data_directory");
}

export interface StorageInstanceUsage {
  id: string;
  name: string;
  bytes: number;
}

export interface StorageUsage {
  totalBytes: number;
  instances: StorageInstanceUsage[];
  sharedGameBytes: number;
  cacheBytes: number;
  skinsBytes: number;
  launcherDataBytes: number;
}

export async function getStorageUsage(): Promise<StorageUsage> {
  return invoke<StorageUsage>("get_storage_usage");
}

export async function openDataDirectory(): Promise<void> {
  return invoke<void>("open_data_directory");
}

export async function cleanCacheDirectory(): Promise<number> {
  return invoke<number>("clean_cache_directory");
}

export async function cleanLogsDirectory(): Promise<number> {
  return invoke<number>("clean_logs_directory");
}
