import { invoke } from "@tauri-apps/api/core";

export type SkinVariant = "classic" | "slim";

export interface SkinInfo {
  url: string | null;
  variant: SkinVariant;
}

export interface CapeInfo {
  id: string;
  url: string;
  alias: string;
  active: boolean;
}

export interface SkinAndCapes {
  skin: SkinInfo;
  capes: CapeInfo[];
}

const SKIN_CACHE_TTL_MS = 15 * 60 * 1000;
const SKIN_CACHE_PREFIX = "nightverix:skin-info:v1:";
const skinInfoMemory = new Map<string, { savedAt: number; value: SkinAndCapes }>();
const skinInfoPending = new Map<string, Promise<SkinAndCapes>>();

function readCachedSkinInfo(accountId: string) {
  const inMemory = skinInfoMemory.get(accountId);
  if (inMemory) return inMemory;
  try {
    const raw = localStorage.getItem(`${SKIN_CACHE_PREFIX}${accountId}`);
    if (!raw) return null;
    const cached = JSON.parse(raw) as { savedAt: number; value: SkinAndCapes };
    if (!cached?.savedAt || !cached.value?.skin) return null;
    skinInfoMemory.set(accountId, cached);
    return cached;
  } catch {
    return null;
  }
}

function storeSkinInfo(accountId: string, value: SkinAndCapes) {
  const cached = { savedAt: Date.now(), value };
  skinInfoMemory.set(accountId, cached);
  try {
    localStorage.setItem(`${SKIN_CACHE_PREFIX}${accountId}`, JSON.stringify(cached));
  } catch {}
  return value;
}

export function invalidateSkinInfo(accountId: string) {
  skinInfoMemory.delete(accountId);
  try {
    localStorage.removeItem(`${SKIN_CACHE_PREFIX}${accountId}`);
  } catch {}
}

export async function getSkinInfo(accountId: string): Promise<SkinAndCapes> {
  const cached = readCachedSkinInfo(accountId);
  if (cached && Date.now() - cached.savedAt < SKIN_CACHE_TTL_MS) return cached.value;

  const pending = skinInfoPending.get(accountId);
  if (pending) return pending;

  const request = invoke<SkinAndCapes>("get_skin_info", { accountId })
    .then((value) => storeSkinInfo(accountId, value))
    .catch((error) => {
      if (cached) return cached.value;
      throw error;
    })
    .finally(() => skinInfoPending.delete(accountId));
  skinInfoPending.set(accountId, request);
  return request;
}

export async function uploadSkin(
  accountId: string,
  filePath: string,
  variant: SkinVariant,
): Promise<SkinAndCapes> {
  return invoke<SkinAndCapes>("upload_skin", { accountId, filePath, variant }).then((value) =>
    storeSkinInfo(accountId, value),
  );
}

export async function resetSkin(accountId: string): Promise<void> {
  await invoke<void>("reset_skin", { accountId });
  invalidateSkinInfo(accountId);
}

export async function setSkinVariant(
  accountId: string,
  variant: SkinVariant,
): Promise<SkinAndCapes> {
  return invoke<SkinAndCapes>("set_skin_variant", { accountId, variant }).then((value) =>
    storeSkinInfo(accountId, value),
  );
}

export async function setActiveCape(accountId: string, capeId: string): Promise<void> {
  await invoke<void>("set_active_cape", { accountId, capeId });
  invalidateSkinInfo(accountId);
}

export async function hideCape(accountId: string): Promise<void> {
  await invoke<void>("hide_cape", { accountId });
  invalidateSkinInfo(accountId);
}

export async function pickSkinFile(): Promise<string | null> {
  const { open } = await import("@tauri-apps/plugin-dialog");
  const result = await open({
    multiple: false,
    filters: [{ name: "Imagen PNG", extensions: ["png"] }],
  });
  return typeof result === "string" ? result : null;
}

export interface SavedSkin {
  id: string;
  name: string;
  variant: SkinVariant;
  addedAt: number;
  imageDataUrl: string;
}

export async function listSavedSkins(accountId: string): Promise<SavedSkin[]> {
  return invoke<SavedSkin[]>("list_saved_skins", { accountId });
}

export async function addSkinToLibraryFromFile(
  accountId: string,
  filePath: string,
  name: string,
  variant: SkinVariant,
): Promise<SavedSkin> {
  return invoke<SavedSkin>("add_skin_to_library_from_file", { accountId, filePath, name, variant });
}

export async function addCurrentSkinToLibrary(accountId: string, name: string): Promise<SavedSkin> {
  return invoke<SavedSkin>("add_current_skin_to_library", { accountId, name });
}

export async function wearSavedSkin(accountId: string, skinId: string): Promise<SkinAndCapes> {
  return invoke<SkinAndCapes>("wear_saved_skin", { accountId, skinId }).then((value) =>
    storeSkinInfo(accountId, value),
  );
}

export async function renameSavedSkin(
  accountId: string,
  skinId: string,
  name: string,
): Promise<void> {
  return invoke<void>("rename_saved_skin", { accountId, skinId, name });
}

export async function deleteSavedSkin(accountId: string, skinId: string): Promise<void> {
  return invoke<void>("delete_saved_skin", { accountId, skinId });
}
