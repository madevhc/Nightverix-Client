import { CurseForgeMod, ModSource, searchCurseForgeMods } from "../api";

export const MODRINTH_API = "https://api.modrinth.com/v2";

export interface ModrinthProject {
  project_id: string;
  slug: string;
  title: string;
  description: string;
  categories: string[];
  downloads: number;
  follows: number;
  icon_url: string | null;
  author: string;
  versions: string[];
  latest_version: string;
  date_modified: string;
  license: string;
  client_side: "required" | "optional" | "unsupported";
  server_side: "required" | "optional" | "unsupported";
}

interface ModrinthSearchResult {
  hits: ModrinthProject[];
  total_hits: number;
  limit: number;
  offset: number;
}

interface ModrinthVersionFile {
  url: string;
  filename: string;
  primary: boolean;
  hashes: { sha1?: string };
}

interface ModrinthVersion {
  id: string;
  version_number: string;
  game_versions: string[];
  loaders: string[];
  files: ModrinthVersionFile[];
}

export const MC_VERSIONS = [
  "Cualquier versión",
  "1.21.4",
  "1.21.1",
  "1.20.6",
  "1.20.4",
  "1.20.1",
  "1.19.4",
  "1.18.2",
  "1.16.5",
  "1.12.2",
];

export const LOADERS = ["Cualquier loader", "fabric", "forge", "neoforge", "quilt"];

export const SORT_OPTIONS: { value: string; label: string }[] = [
  { value: "relevance", label: "Relevancia" },
  { value: "downloads", label: "Descargas" },
  { value: "follows", label: "Seguidos" },
  { value: "newest", label: "Más nuevos" },
  { value: "updated", label: "Actualizados" },
];

export const CATEGORIES = [
  ["adventure", "Aventura", "◇"],
  ["decoration", "Decoración", "✦"],
  ["optimization", "Rendimiento", "ϟ"],
  ["utility", "Utilidades", "⌘"],
  ["equipment", "Equipamiento", "⚒"],
  ["food", "Comida", "♨"],
  ["technology", "Tecnología", "⚙"],
  ["magic", "Magia", "✧"],
  ["worldgen", "Mundos", "◎"],
  ["storage", "Almacenamiento", "▣"],
  ["library", "Bibliotecas", "▤"],
  ["mobs", "Criaturas", "♟"],
] as const;

export const categoryLabel = (id: string) => CATEGORIES.find((c) => c[0] === id)?.[1] ?? id;
export const SOURCE_LABEL: Record<ModSource, string> = {
  modrinth: "Modrinth",
  curseforge: "CurseForge",
};

export interface ModResult {
  id: string;
  source: ModSource;
  slug: string;
  title: string;
  description: string;
  author: string;
  downloads: number;
  iconUrl: string | null;
  categories: string[];
  clientSide?: "required" | "optional" | "unsupported";
  serverSide?: "required" | "optional" | "unsupported";
}

export function fromModrinth(p: ModrinthProject): ModResult {
  return {
    id: p.project_id,
    source: "modrinth",
    slug: p.slug,
    title: p.title,
    description: p.description,
    author: p.author,
    downloads: p.downloads,
    iconUrl: p.icon_url,
    categories: p.categories,
    clientSide: p.client_side,
    serverSide: p.server_side,
  };
}

export function fromCurseForge(m: CurseForgeMod): ModResult {
  return {
    id: String(m.id),
    source: "curseforge",
    slug: m.slug,
    title: m.title,
    description: m.summary,
    author: m.author,
    downloads: m.downloadCount,
    iconUrl: m.iconUrl,
    categories: m.categories,
  };
}

export function modPageUrl(mod: Pick<ModResult, "source" | "slug">): string {
  return mod.source === "modrinth"
    ? `https://modrinth.com/mod/${mod.slug}`
    : `https://www.curseforge.com/minecraft/mc-mods/${mod.slug}`;
}

export async function searchModrinth(
  query: string,
  loader: string,
  mcVersion: string,
  sortBy: string,
  offset = 0,
  category = "",
  environment = "",
): Promise<{ hits: ModResult[]; totalHits: number }> {
  const facets: string[][] = [["project_type:mod"]];
  if (loader && loader !== "Cualquier loader") facets.push([`categories:${loader}`]);
  if (mcVersion && mcVersion !== "Cualquier versión") facets.push([`versions:${mcVersion}`]);

  if (category) facets.push([`categories:${category}`]);
  if (environment) facets.push([`${environment}_side:required`, `${environment}_side:optional`]);
  const params = new URLSearchParams({
    query: query.trim(),
    facets: JSON.stringify(facets),
    index: sortBy,
    limit: "20",
    offset: String(offset),
  });

  const res = await fetch(`${MODRINTH_API}/search?${params}`);
  if (!res.ok) throw new Error(`Modrinth API ${res.status}`);
  const data = (await res.json()) as ModrinthSearchResult;
  return { hits: data.hits.map(fromModrinth), totalHits: data.total_hits };
}

export async function searchCurseForge(
  query: string,
  loader: string,
  mcVersion: string,
  sortBy: string,
  offset = 0,
): Promise<{ hits: ModResult[]; totalHits: number }> {
  const data = await searchCurseForgeMods(query, loader, mcVersion, sortBy, offset);
  return { hits: data.hits.map(fromCurseForge), totalHits: data.totalHits };
}

export async function findBestModrinthFile(
  projectId: string,
  gameVersion: string,
  loader: string,
): Promise<{ file: ModrinthVersionFile; versionNumber: string } | null> {
  const params = new URLSearchParams({
    loaders: JSON.stringify([loader]),
    game_versions: JSON.stringify([gameVersion]),
  });
  const res = await fetch(`${MODRINTH_API}/project/${projectId}/version?${params}`);
  if (!res.ok) throw new Error(`Modrinth API ${res.status}`);
  const versions = (await res.json()) as ModrinthVersion[];
  if (versions.length === 0) return null;

  const best = versions[0];
  const file = best.files.find((f) => f.primary) ?? best.files[0];
  if (!file) return null;
  return { file, versionNumber: best.version_number };
}
