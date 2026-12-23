import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { PageScene } from "../components/PageScene";
import {
  Instance,
  InstalledMod,
  ModSource,
  getCurseForgeModsByIds,
  installCurseForgeMod,
  installMod,
  listInstalledMods,
  listInstances,
  onModsChanged,
  removeMod,
} from "../api";
import "./Mods.css";
import {
  MODRINTH_API,
  ModrinthProject,
  MC_VERSIONS,
  LOADERS,
  SORT_OPTIONS,
  CATEGORIES,
  SOURCE_LABEL,
  ModResult,
  fromModrinth,
  fromCurseForge,
  modPageUrl,
  searchModrinth,
  searchCurseForge,
  findBestModrinthFile,
} from "../lib/modCatalog";
import { ModCard, DefaultModIcon } from "../components/mods/ModCard";

export default function Mods() {
  const [searchParams, setSearchParams] = useSearchParams();

  const [source, setSource] = useState<ModSource>("modrinth");
  const [category, setCategory] = useState("");
  const [environment, setEnvironment] = useState("");
  const [showCategories, setShowCategories] = useState(false);
  const [gameVersions, setGameVersions] = useState(MC_VERSIONS.slice(1));
  const searchGeneration = useRef(0);
  useEffect(() => {
    const controller = new AbortController();
    fetch(`${MODRINTH_API}/tag/game_version`, { signal: controller.signal })
      .then((r) => {
        if (!r.ok) throw new Error();
        return r.json();
      })
      .then((versions: { version: string; version_type: string }[]) =>
        setGameVersions(versions.filter((v) => v.version_type === "release").map((v) => v.version)),
      )
      .catch(() => {});
    return () => controller.abort();
  }, []);
  const [query, setQuery] = useState("");
  const [loader, setLoader] = useState("fabric");
  const [mcVersion, setMcVersion] = useState("Cualquier versión");
  const [sortBy, setSortBy] = useState("relevance");

  const [results, setResults] = useState<ModResult[]>([]);
  const [total, setTotal] = useState(0);
  const [offset, setOffset] = useState(0);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [hasSearched, setHasSearched] = useState(false);

  const [instances, setInstances] = useState<Instance[]>([]);
  const [selectedInstanceId, setSelectedInstanceId] = useState<string | null>(
    searchParams.get("instance"),
  );
  const [installedMods, setInstalledMods] = useState<InstalledMod[]>([]);
  const [viewMode, setViewMode] = useState<"search" | "installed">("search");
  const [installedInfo, setInstalledInfo] = useState<Record<string, ModResult>>({});
  const [removingFile, setRemovingFile] = useState<string | null>(null);
  const [installingId, setInstallingId] = useState<string | null>(null);
  const [installError, setInstallError] = useState<string | null>(null);

  const inputRef = useRef<HTMLInputElement>(null);
  const debounceRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const moddableInstances = useMemo(
    () =>
      instances.filter((i) => {
        if (!i.installed || i.loader === "vanilla") return false;
        if (source === "curseforge") return i.loader === "forge" || i.loader === "neoforge";
        return true;
      }),
    [instances, source],
  );
  const selectedInstance = moddableInstances.find((i) => i.id === selectedInstanceId) ?? null;

  useEffect(() => {
    listInstances().then((list) => {
      setInstances(list);
      const moddableOnes = list.filter((i) => i.loader !== "vanilla" && i.installed);
      if (!selectedInstanceId && moddableOnes.length > 0) {
        setSelectedInstanceId(moddableOnes[0].id);
      }
    });
  }, []);

  useEffect(() => {
    if (!selectedInstance && moddableInstances.length > 0) {
      setSelectedInstanceId(moddableInstances[0].id);
    }
  }, [source, moddableInstances]);

  useEffect(() => {
    if (selectedInstance) {
      setMcVersion(selectedInstance.versionId);
      setLoader(selectedInstance.loader);
      setSearchParams({ instance: selectedInstance.id }, { replace: true });
      refreshInstalled(selectedInstance.id);
    } else {
      setInstalledMods([]);
    }
  }, [selectedInstanceId, instances]);

  useEffect(() => {
    const unlisten = onModsChanged((instanceId) => {
      if (instanceId === selectedInstanceId) refreshInstalled(instanceId);
    });
    return () => {
      unlisten.then((f) => f());
    };
  }, [selectedInstanceId]);

  async function refreshInstalled(instanceId: string) {
    setInstalledMods(await listInstalledMods(instanceId));
  }

  useEffect(() => {
    const modrinthIds = [
      ...new Set(
        installedMods
          .filter((m) => m.source === "modrinth" && m.projectId)
          .map((m) => m.projectId as string),
      ),
    ];
    const curseforgeIds = [
      ...new Set(
        installedMods
          .filter((m) => m.source === "curseforge" && m.projectId)
          .map((m) => Number(m.projectId)),
      ),
    ];

    const missingModrinth = modrinthIds.filter((id) => !installedInfo[`modrinth:${id}`]);
    const missingCurseforge = curseforgeIds.filter((id) => !installedInfo[`curseforge:${id}`]);

    if (missingModrinth.length > 0) {
      fetch(`${MODRINTH_API}/projects?ids=${encodeURIComponent(JSON.stringify(missingModrinth))}`)
        .then((res) =>
          res.ok ? res.json() : Promise.reject(new Error(`Modrinth API ${res.status}`)),
        )
        .then((projects: ModrinthProject[]) => {
          setInstalledInfo((prev) => {
            const next = { ...prev };
            for (const p of projects) next[`modrinth:${p.project_id}`] = fromModrinth(p);
            return next;
          });
        })
        .catch(() => {});
    }

    if (missingCurseforge.length > 0) {
      getCurseForgeModsByIds(missingCurseforge)
        .then((mods) => {
          setInstalledInfo((prev) => {
            const next = { ...prev };
            for (const m of mods) next[`curseforge:${m.id}`] = fromCurseForge(m);
            return next;
          });
        })
        .catch(() => {});
    }
  }, [installedMods]);

  async function handleRemoveInstalled(mod: InstalledMod) {
    if (!selectedInstance) return;
    setRemovingFile(mod.filename);
    try {
      await removeMod(selectedInstance.id, mod.filename);
      await refreshInstalled(selectedInstance.id);
    } finally {
      setRemovingFile(null);
    }
  }

  const doSearch = useCallback(
    async (src: ModSource, q: string, ld: string, mv: string, sort: string, off = 0) => {
      const generation = ++searchGeneration.current;
      setLoading(true);
      if (off === 0) setResults([]);
      setError(null);
      setHasSearched(true);
      try {
        const data =
          src === "modrinth"
            ? await searchModrinth(q, ld, mv, sort, off, category, environment)
            : await searchCurseForge(q, ld, mv, sort, off);
        if (generation !== searchGeneration.current) return;
        if (off === 0) {
          setResults(data.hits);
        } else {
          setResults((prev) => [...prev, ...data.hits]);
        }
        setTotal(data.totalHits);
        setOffset(off + data.hits.length);
      } catch (err) {
        if (generation !== searchGeneration.current) return;
        setError(`No se pudo conectar con ${SOURCE_LABEL[src]}: ${String(err)}`);
      } finally {
        if (generation === searchGeneration.current) setLoading(false);
      }
    },
    [category, environment],
  );

  useEffect(() => {
    ++searchGeneration.current;
    setLoading(true);
    setResults([]);
    if (debounceRef.current) clearTimeout(debounceRef.current);
    debounceRef.current = setTimeout(() => {
      setOffset(0);
      void doSearch(source, query, loader, mcVersion, sortBy, 0);
    }, 380);
    return () => {
      if (debounceRef.current) clearTimeout(debounceRef.current);
    };
  }, [source, query, loader, mcVersion, sortBy, doSearch]);

  async function handleInstall(mod: ModResult) {
    if (!selectedInstance) return;
    setInstallingId(mod.id);
    setInstallError(null);
    try {
      if (mod.source === "modrinth") {
        const best = await findBestModrinthFile(
          mod.id,
          selectedInstance.versionId,
          selectedInstance.loader,
        );
        if (!best) {
          setInstallError(
            `"${mod.title}" no tiene una versión compatible con ${selectedInstance.versionId} (${selectedInstance.loader}).`,
          );
          return;
        }
        await installMod(
          selectedInstance.id,
          best.file.url,
          best.file.filename,
          best.file.hashes.sha1 ?? null,
          mod.id,
        );
      } else {
        await installCurseForgeMod(
          selectedInstance.id,
          Number(mod.id),
          selectedInstance.versionId,
          selectedInstance.loader,
        );
      }
      await refreshInstalled(selectedInstance.id);
    } catch (err) {
      setInstallError(String(err));
    } finally {
      setInstallingId(null);
    }
  }

  async function handleUninstall(mod: ModResult) {
    if (!selectedInstance) return;
    const installedEntry = installedMods.find(
      (m) => m.projectId === mod.id && m.source === mod.source,
    );
    if (!installedEntry) return;
    await removeMod(selectedInstance.id, installedEntry.filename);
    await refreshInstalled(selectedInstance.id);
  }

  const installedKeys = new Set(
    installedMods.filter((m) => m.source && m.projectId).map((m) => `${m.source}:${m.projectId}`),
  );

  return (
    <PageScene>
      <div className="mods">
        <header className="mods__header">
          <div>
            <span className="mods__eyebrow">PERSONALIZA TU MINECRAFT</span>
            <h1>Descubre tu próximo mod</h1>
            <p>Explora, encuentra e instala en tu instancia.</p>
          </div>
          <span className={`mods__source-badge mods__source-badge--${source}`}>
            {SOURCE_LABEL[source]}
          </span>
        </header>

        <div className="mods__instance-picker">
          {moddableInstances.length === 0 ? (
            <p className="mods__instance-hint">
              {source === "curseforge" ? (
                <>
                  No tenés ninguna instancia de <strong>Forge</strong> o <strong>NeoForge</strong>{" "}
                  lista todavía — CurseForge solo permite instalar en esos dos loaders desde acá.
                  Creá una desde la Biblioteca, o cambiá a Modrinth para instalar en Fabric/Quilt.
                </>
              ) : (
                <>
                  No tenés ninguna instancia con mods (<strong>Fabric</strong>,{" "}
                  <strong>Forge</strong> o <strong>NeoForge</strong>) lista todavía. Creá una desde
                  la Biblioteca para poder instalar mods.
                </>
              )}
            </p>
          ) : (
            <>
              <span className="mods__instance-label">Instalar en:</span>
              <select
                value={selectedInstanceId ?? ""}
                onChange={(e) => setSelectedInstanceId(e.target.value)}
              >
                {moddableInstances.map((i) => (
                  <option key={i.id} value={i.id}>
                    {i.name} · {i.versionId} · {i.loader}
                  </option>
                ))}
              </select>
            </>
          )}
        </div>

        {installError && (
          <div className="mods__error">
            <span>⚠</span> {installError}
          </div>
        )}

        {selectedInstance && (
          <div className="mods__tabs">
            <button
              type="button"
              className={`mods__tab ${viewMode === "search" ? "mods__tab--active" : ""}`}
              onClick={() => setViewMode("search")}
            >
              Buscar
            </button>
            <button
              type="button"
              className={`mods__tab ${viewMode === "installed" ? "mods__tab--active" : ""}`}
              onClick={() => setViewMode("installed")}
            >
              Instalados {installedMods.length > 0 && `(${installedMods.length})`}
            </button>
          </div>
        )}

        {viewMode === "installed" && selectedInstance && (
          <div className="mods__installed-list">
            {installedMods.length === 0 && (
              <p className="mods__instance-hint">
                Todavía no has instalado ningún mod en esta instancia.
              </p>
            )}
            {installedMods.map((mod) => {
              const info =
                mod.source && mod.projectId
                  ? installedInfo[`${mod.source}:${mod.projectId}`]
                  : undefined;
              return (
                <div key={mod.filename} className="mods__installed-row">
                  <div className="mods__installed-icon">
                    {info?.iconUrl ? (
                      <img src={info.iconUrl} alt="" width={36} height={36} />
                    ) : (
                      <DefaultModIcon />
                    )}
                  </div>
                  <div className="mods__installed-info">
                    <span className="mods__installed-title">{info?.title ?? mod.filename}</span>
                    <span className="mods__installed-meta">
                      {mod.filename} · {(mod.sizeBytes / 1024 / 1024).toFixed(1)} MB
                    </span>
                  </div>
                  {mod.source && (
                    <span className={`mods__source-badge mods__source-badge--${mod.source}`}>
                      {SOURCE_LABEL[mod.source]}
                    </span>
                  )}
                  {info && (
                    <a
                      href={modPageUrl(info)}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="mods__installed-link"
                    >
                      Ver en {SOURCE_LABEL[info.source]}
                    </a>
                  )}
                  <button
                    type="button"
                    className="mods__installed-remove"
                    onClick={() => handleRemoveInstalled(mod)}
                    disabled={removingFile === mod.filename}
                  >
                    {removingFile === mod.filename ? "Quitando…" : "Quitar"}
                  </button>
                </div>
              );
            })}
          </div>
        )}

        {viewMode === "search" && (
          <>
            <div className="mods__toolbar">
              <div className="mods__search">
                <SearchIcon />
                <input
                  ref={inputRef}
                  aria-label="Buscar mods"
                  placeholder={`Buscar en ${SOURCE_LABEL[source]}…`}
                  value={query}
                  onChange={(e) => setQuery(e.target.value)}
                />
                {query && (
                  <button
                    className="mods__search-clear"
                    aria-label="Borrar búsqueda"
                    onClick={() => setQuery("")}
                  >
                    ✕
                  </button>
                )}
              </div>
              <div className="mods__filters">
                <select
                  aria-label="Ordenar resultados"
                  value={sortBy}
                  onChange={(e) => setSortBy(e.target.value)}
                >
                  {SORT_OPTIONS.map((o) => (
                    <option key={o.value} value={o.value}>
                      {o.label}
                    </option>
                  ))}
                </select>
              </div>
              <div className="mods__source-toggle" role="tablist" aria-label="Fuente de mods">
                {(["modrinth", "curseforge"] as ModSource[]).map((s) => (
                  <button
                    key={s}
                    type="button"
                    role="tab"
                    aria-selected={source === s}
                    className={`mods__source-btn ${source === s ? "mods__source-btn--active" : ""}`}
                    onClick={() => {
                      setSource(s);
                      setCategory("");
                      setEnvironment("");
                    }}
                  >
                    {SOURCE_LABEL[s]}
                  </button>
                ))}
              </div>
            </div>
            <div className="mods__browse">
              <section
                className="mods__results"
                aria-label="Resultados de mods"
                aria-busy={loading}
              >
                <div className="mods__results-heading" role="status">
                  <strong>
                    {loading ? "Buscando mods…" : `${total.toLocaleString("es-ES")} resultados`}
                  </strong>
                  <span>{SOURCE_LABEL[source]}</span>
                </div>
                {error && (
                  <div className="mods__error">
                    <span>⚠</span> {error}
                  </div>
                )}

                {loading && results.length === 0 && (
                  <div className="mods__grid">
                    {Array.from({ length: 8 }).map((_, i) => (
                      <div key={i} className="mods__skeleton" />
                    ))}
                  </div>
                )}

                {!loading && hasSearched && results.length === 0 && !error && (
                  <div className="mods__empty">
                    <p>
                      Sin resultados para "<strong>{query}</strong>".
                    </p>
                    <button type="button" onClick={() => setQuery("")}>
                      Limpiar búsqueda
                    </button>
                  </div>
                )}

                {results.length > 0 && (
                  <>
                    <div className="mods__grid">
                      {results.map((mod) => (
                        <ModCard
                          key={`${mod.source}:${mod.id}`}
                          mod={mod}
                          installed={installedKeys.has(`${mod.source}:${mod.id}`)}
                          installing={installingId === mod.id}
                          canInstall={!!selectedInstance}
                          onInstall={() => handleInstall(mod)}
                          onUninstall={() => handleUninstall(mod)}
                        />
                      ))}
                    </div>

                    {offset < total && (
                      <div className="mods__load-more">
                        <button
                          type="button"
                          disabled={loading}
                          onClick={() =>
                            void doSearch(source, query, loader, mcVersion, sortBy, offset)
                          }
                        >
                          {loading ? "Cargando…" : `Cargar más (${total - offset} restantes)`}
                        </button>
                      </div>
                    )}
                  </>
                )}
              </section>
              <aside className="mods__sidebar" aria-label="Filtros de mods">
                <div className="mods__filter-heading">
                  <h2>Filtros</h2>
                  <button
                    onClick={() => {
                      setCategory("");
                      setEnvironment("");
                      setLoader("Cualquier loader");
                      setMcVersion("Cualquier versión");
                    }}
                  >
                    Limpiar
                  </button>
                </div>
                {source === "modrinth" && (
                  <fieldset>
                    <legend>Categorías</legend>
                    <div className="mods__chips">
                      {(showCategories ? CATEGORIES : CATEGORIES.slice(0, 6)).map(
                        ([id, label, icon]) => (
                          <button
                            key={id}
                            aria-pressed={category === id}
                            onClick={() => setCategory(category === id ? "" : id)}
                          >
                            <span aria-hidden="true">{icon}</span>
                            {label}
                          </button>
                        ),
                      )}
                    </div>
                    <button
                      className="mods__show-more"
                      aria-expanded={showCategories}
                      onClick={() => setShowCategories(!showCategories)}
                    >
                      {showCategories ? "▴ Ver menos" : `▾ Ver ${CATEGORIES.length - 6} más`}
                    </button>
                  </fieldset>
                )}
                <fieldset>
                  <legend>Loader</legend>
                  <div className="mods__chips">
                    {LOADERS.slice(1).map((l) => (
                      <button
                        key={l}
                        aria-pressed={loader === l}
                        onClick={() => setLoader(loader === l ? "Cualquier loader" : l)}
                      >
                        <span aria-hidden="true">
                          {
                            (
                              { fabric: "◈", forge: "⚒", neoforge: "◆", quilt: "▦" } as Record<
                                string,
                                string
                              >
                            )[l]
                          }
                        </span>
                        {l === "neoforge" ? "NeoForge" : l.charAt(0).toUpperCase() + l.slice(1)}
                      </button>
                    ))}
                  </div>
                </fieldset>
                {source === "modrinth" && (
                  <fieldset>
                    <legend>Entorno</legend>
                    <div className="mods__chips">
                      {[
                        ["client", "▣", "Cliente"],
                        ["server", "▤", "Servidor"],
                      ].map(([id, icon, label]) => (
                        <button
                          key={id}
                          aria-pressed={environment === id}
                          onClick={() => setEnvironment(environment === id ? "" : id)}
                        >
                          <span aria-hidden="true">{icon}</span>
                          {label}
                        </button>
                      ))}
                    </div>
                  </fieldset>
                )}
                <fieldset>
                  <legend>Versión de Minecraft</legend>
                  <select
                    aria-label="Versión de Minecraft"
                    value={mcVersion}
                    onChange={(e) => setMcVersion(e.target.value)}
                  >
                    {[
                      ...new Set([
                        "Cualquier versión",
                        ...instances.map((i) => i.versionId),
                        ...gameVersions,
                      ]),
                    ].map((v) => (
                      <option key={v}>{v}</option>
                    ))}
                  </select>
                </fieldset>
                {selectedInstance && (
                  <div className="mods__compatibility">
                    <strong>Tu instancia</strong>
                    <span>{selectedInstance.name}</span>
                    <small>
                      {selectedInstance.versionId} · {selectedInstance.loader}
                    </small>
                    <button
                      onClick={() => {
                        setLoader(selectedInstance.loader);
                        setMcVersion(selectedInstance.versionId);
                      }}
                    >
                      Usar su versión y loader
                    </button>
                  </div>
                )}
                {source === "curseforge" && (
                  <p className="mods__filter-note">
                    Filtros disponibles: loader y versión de Minecraft.
                  </p>
                )}
              </aside>
            </div>
          </>
        )}
      </div>
    </PageScene>
  );
}

function SearchIcon() {
  return (
    <svg width="15" height="15" viewBox="0 0 24 24" fill="none">
      <circle cx="11" cy="11" r="6.5" stroke="currentColor" strokeWidth="1.6" />
      <path d="M20 20l-4-4" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" />
    </svg>
  );
}
