import { invoke } from "@tauri-apps/api/core";
import { listen } from "@tauri-apps/api/event";

export type ModSource = "modrinth" | "curseforge";

export interface InstalledMod {
  filename: string;
  sizeBytes: number;
  projectId: string | null;
  source: ModSource | null;
}

export async function listInstalledMods(instanceId: string): Promise<InstalledMod[]> {
  return invoke<InstalledMod[]>("list_installed_mods", { instanceId });
}

export async function installMod(
  instanceId: string,
  downloadUrl: string,
  filename: string,
  sha1: string | null,
  projectId: string | null,
): Promise<void> {
  return invoke<void>("install_mod", { instanceId, downloadUrl, filename, sha1, projectId });
}

export async function removeMod(instanceId: string, filename: string): Promise<void> {
  return invoke<void>("remove_mod", { instanceId, filename });
}

export function onModsChanged(callback: (instanceId: string) => void) {
  return listen<string>("mods-changed", (event) => callback(event.payload));
}

export interface CurseForgeMod {
  id: number;
  slug: string;
  title: string;
  summary: string;
  downloadCount: number;
  iconUrl: string | null;
  author: string;
  categories: string[];
}

export interface CurseForgeSearchResult {
  hits: CurseForgeMod[];
  totalHits: number;
}

export async function searchCurseForgeMods(
  query: string,
  loader: string,
  mcVersion: string,
  sortBy: string,
  offset = 0,
): Promise<CurseForgeSearchResult> {
  return invoke<CurseForgeSearchResult>("search_curseforge_mods", {
    query,
    loader,
    mcVersion,
    sortBy,
    offset,
  });
}

export async function getCurseForgeModsByIds(ids: number[]): Promise<CurseForgeMod[]> {
  return invoke<CurseForgeMod[]>("get_curseforge_mods_by_ids", { ids });
}

export async function installCurseForgeMod(
  instanceId: string,
  modId: number,
  gameVersion: string,
  loader: string,
): Promise<void> {
  return invoke<void>("install_curseforge_mod", { instanceId, modId, gameVersion, loader });
}
