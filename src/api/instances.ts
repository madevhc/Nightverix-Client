import { invoke } from "@tauri-apps/api/core";
import { listen } from "@tauri-apps/api/event";

export interface Instance {
  id: string;
  name: string;
  versionId: string;
  loader: string;
  loaderVersion: string | null;
  createdAt: number;
  installed: boolean;
}

export interface VersionSummary {
  id: string;
  kind: string;
  releaseTime: string;
}

export interface VersionManifestSummary {
  latestRelease: string;
  latestSnapshot: string;
  versions: VersionSummary[];
}

export interface DownloadProgress {
  instanceId?: string | null;
  requestId?: string | null;
  stage: "manifest" | "client" | "libraries" | "assets" | "fabric" | "forge" | "java" | "done";
  current: number;
  total: number;
  detail: string;
}

export async function listInstances(): Promise<Instance[]> {
  return invoke<Instance[]>("list_instances");
}

export async function createInstance(
  name: string,
  versionId: string,
  loader: "vanilla" | "fabric" | "forge" | "neoforge" = "vanilla",
  loaderVersion: string | null = null,
): Promise<Instance> {
  return invoke<Instance>("create_instance", { name, versionId, loader, loaderVersion });
}

export interface FabricLoaderVersion {
  version: string;
  stable: boolean;
}

export async function getFabricLoaderVersions(gameVersion: string): Promise<FabricLoaderVersion[]> {
  return invoke<FabricLoaderVersion[]>("get_fabric_loader_versions", { gameVersion });
}

export async function getForgeVersions(
  flavor: "forge" | "neoforge",
  gameVersion: string,
): Promise<string[]> {
  return invoke<string[]>("get_forge_versions", { flavor, gameVersion });
}

export async function deleteInstance(id: string): Promise<void> {
  return invoke<void>("delete_instance", { id });
}

export async function openInstanceFolder(instanceId: string): Promise<void> {
  return invoke<void>("open_instance_folder", { instanceId });
}

export async function getVersionManifest(): Promise<VersionManifestSummary> {
  return invoke<VersionManifestSummary>("get_version_manifest");
}

export async function downloadInstance(instanceId: string, requestId?: string): Promise<void> {
  return invoke<void>("download_instance", { instanceId, requestId });
}

export const NIGHTVERIX_UI_MC_VERSION = "1.21.11";

export function supportsNightverixUi(instance: Pick<Instance, "loader" | "versionId">): boolean {
  return instance.loader === "fabric" && instance.versionId === NIGHTVERIX_UI_MC_VERSION;
}

const NIGHTVERIX_RUNTIME_MC_VERSIONS = [
  "1.16.5",
  "1.17.1",
  "1.18.1",
  "1.18.2",
  "1.19",
  "1.19.1",
  "1.19.2",
  "1.19.3",
  "1.19.4",
  "1.20",
  "1.20.1",
  "1.20.2",
  "1.20.3",
  "1.20.4",
  "1.20.5",
  "1.20.6",
  "1.21",
  "1.21.1",
  "1.21.2",
  "1.21.3",
  "1.21.4",
  "1.21.5",
  "1.21.6",
  "1.21.7",
  "1.21.8",
  "1.21.9",
  "1.21.10",
  "1.21.11",
];
const VANILLA_ONLY_MC_VERSIONS = ["1.7.10", "1.8.9", "1.12.2"];
const NIGHTVERIX_RUNTIME_LOADERS = ["vanilla", "fabric", "forge", "neoforge"];

export function supportsNightverixRuntime(
  instance: Pick<Instance, "loader" | "versionId">,
): boolean {
  if (VANILLA_ONLY_MC_VERSIONS.includes(instance.versionId)) return instance.loader === "vanilla";
  const unsupportedForge =
    instance.loader === "forge" && ["1.16.5", "1.17.1"].includes(instance.versionId);
  return (
    !unsupportedForge &&
    NIGHTVERIX_RUNTIME_LOADERS.includes(instance.loader) &&
    NIGHTVERIX_RUNTIME_MC_VERSIONS.includes(instance.versionId)
  );
}

export async function launchInstance(
  instanceId: string,
  useNightverixUi: boolean = false,
  useNightverixRuntime: boolean = false,
): Promise<void> {
  return invoke<void>("launch_instance", { instanceId, useNightverixUi, useNightverixRuntime });
}

export interface RunningInstanceInfo {
  instanceId: string;
  versionId: string;
  pid: number;
  startedAt: number;
}

export interface InstanceStats {
  memoryMb: number;
  cpuPercent: number;
  gpuPercent: number | null;
  gpuMemoryMb: number | null;
}

export async function listRunningInstances(): Promise<RunningInstanceInfo[]> {
  return invoke<RunningInstanceInfo[]>("list_running_instances");
}

export async function getInstanceStats(instanceId: string): Promise<InstanceStats> {
  return invoke<InstanceStats>("get_instance_stats", { instanceId });
}

export function onDownloadProgress(callback: (progress: DownloadProgress) => void) {
  return listen<DownloadProgress>("download-progress", (event) => callback(event.payload));
}

export function onGameLog(callback: (payload: { instanceId: string; line: string }) => void) {
  return listen<unknown>("game-log", (event) => {
    const payload = event.payload;
    if (
      typeof payload === "object" &&
      payload !== null &&
      "instanceId" in payload &&
      "line" in payload &&
      typeof payload.instanceId === "string" &&
      typeof payload.line === "string"
    ) {
      callback({ instanceId: payload.instanceId, line: payload.line });
    }
  });
}

export function onGameExit(callback: (info: { instanceId: string; code: number }) => void) {
  return listen<{ instanceId: string; code: number }>("game-exit", (event) =>
    callback(event.payload),
  );
}

export function onInstancesChanged(callback: () => void) {
  return listen<void>("instances-changed", () => callback());
}
