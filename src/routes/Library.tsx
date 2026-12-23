import { useEffect, useState } from "react";
import { BackButton } from "../components/ui/BackButton";
import { Button } from "../components/ui/Button";
import {
  DownloadProgress,
  FabricLoaderVersion,
  Instance,
  VersionSummary,
  createInstance,
  deleteInstance,
  getFabricLoaderVersions,
  getForgeVersions,
  getVersionManifest,
  listInstances,
} from "../api";
import { useRunningInstances } from "../context/RunningInstancesContext";
import { PageScene, PageHeader } from "../components/PageScene";
import "./Library.css";
import { useDownloads } from "../context/DownloadContext";
import { InstanceTransfer } from "../components/InstanceTransfer";
import { GridView } from "../components/library/InstanceGrid";

type View = "grid" | "pick-loader" | "pick-version" | "pick-loader-version" | "name";

const LOADERS: {
  id: "vanilla" | "fabric" | "forge" | "neoforge";
  label: string;
  description: string;
  available: boolean;
}[] = [
  {
    id: "vanilla",
    label: "Vanilla",
    description: "Minecraft tal cual, sin mods.",
    available: true,
  },
  {
    id: "fabric",
    label: "Fabric",
    description: "Ligero, ideal para la mayoría de mods modernos.",
    available: true,
  },
  {
    id: "forge",
    label: "Forge",
    description: "El loader más veterano, con el catálogo de mods más grande.",
    available: true,
  },
  {
    id: "neoforge",
    label: "NeoForge",
    description: "Continuación moderna de Forge.",
    available: true,
  },
];

export const STAGE_LABEL: Record<DownloadProgress["stage"], string> = {
  manifest: "Consultando versión…",
  client: "Descargando cliente…",
  libraries: "Descargando librerías…",
  assets: "Descargando assets…",
  java: "Instalando Java…",
  fabric: "Instalando Fabric…",
  forge: "Instalando Forge / NeoForge…",
  done: "Completado",
};

const STEP_LABEL: Record<View, string> = {
  grid: "",
  "pick-loader": "Elige el tipo de instancia",
  "pick-version": "Elige la versión de Minecraft",
  "pick-loader-version": "Elige la versión del cargador",
  name: "Ponle un nombre",
};

const BACK_LABEL: Record<View, string> = {
  grid: "Volver a la biblioteca",
  "pick-loader": "Volver al tipo de instancia",
  "pick-version": "Volver a la versión de Minecraft",
  "pick-loader-version": "Volver a la versión del cargador",
  name: "Volver al nombre",
};

function getPreviousView(view: View, loader: string): View {
  switch (view) {
    case "name":
      return loader === "vanilla" ? "pick-version" : "pick-loader-version";
    case "pick-loader-version":
      return "pick-version";
    case "pick-version":
      return "pick-loader";
    default:
      return "grid";
  }
}

export default function Library() {
  const [view, setView] = useState<View>("grid");
  const [instances, setInstances] = useState<Instance[]>([]);
  const [loaded, setLoaded] = useState(false);

  const [versions, setVersions] = useState<VersionSummary[] | null>(null);
  const [showSnapshots, setShowSnapshots] = useState(false);
  const [search, setSearch] = useState("");
  const [pickedLoader, setPickedLoader] = useState<"vanilla" | "fabric" | "forge" | "neoforge">(
    "vanilla",
  );
  const [pickedVersion, setPickedVersion] = useState<string | null>(null);
  const [loaderVersions, setLoaderVersions] = useState<FabricLoaderVersion[] | null>(null);
  const [loaderVersionsError, setLoaderVersionsError] = useState<string | null>(null);
  const [pickedLoaderVersion, setPickedLoaderVersion] = useState<string | null>(null);
  const [name, setName] = useState("");

  const {
    downloadingId,
    progress,
    percent,
    downloadError,
    errorInstanceId,
    downloadJavaMissing,
    installingJava,
    completedIds,
    revision,
    start: handleDownload,
    installAndRetry: handleInstallJavaAndRetry,
  } = useDownloads();
  const [versionsError, setVersionsError] = useState<string | null>(null);

  const { isRunning, isLaunching, play, setActiveConsoleId } = useRunningInstances();

  async function refresh() {
    setInstances(await listInstances());
    setLoaded(true);
  }

  useEffect(() => {
    let active = true;
    listInstances()
      .then((items) => {
        if (active) {
          setInstances(items);
          setLoaded(true);
        }
      })
      .catch((e) => {
        if (active) setVersionsError(String(e));
      });
    return () => {
      active = false;
    };
  }, [revision]);

  function openCreate() {
    setView("pick-loader");
    setSearch("");
    if (!versions) {
      getVersionManifest()
        .then((manifest) => setVersions(manifest.versions))
        .catch((err) => setVersionsError(String(err)));
    }
  }

  function pickLoader(loader: "vanilla" | "fabric" | "forge" | "neoforge") {
    setPickedLoader(loader);
    setView("pick-version");
  }

  function pickVersion(id: string) {
    setPickedVersion(id);
    const loaderLabel = LOADERS.find((l) => l.id === pickedLoader)?.label;
    setName(`Minecraft ${id}${pickedLoader !== "vanilla" ? ` (${loaderLabel})` : ""}`);

    if (pickedLoader !== "vanilla") {
      setLoaderVersions(null);
      setLoaderVersionsError(null);
      setPickedLoaderVersion(null);
      setView("pick-loader-version");

      const request =
        pickedLoader === "fabric"
          ? getFabricLoaderVersions(id)
          : getForgeVersions(pickedLoader, id).then((versions) =>
              versions.map((v) => ({ version: v, stable: true })),
            );

      request
        .then((versions) => {
          setLoaderVersions(versions);
          const latestStable = versions.find((v) => v.stable);
          setPickedLoaderVersion((latestStable ?? versions[0])?.version ?? null);
        })
        .catch((err) => setLoaderVersionsError(String(err)));
    } else {
      setView("name");
    }
  }

  async function handleCreate() {
    if (!pickedVersion) return;
    const instance = await createInstance(
      name.trim() || `Minecraft ${pickedVersion}`,
      pickedVersion,
      pickedLoader,
      pickedLoader !== "vanilla" ? pickedLoaderVersion : null,
    );
    setView("grid");
    await refresh();
    handleDownload(instance);
  }

  async function handleDelete(id: string) {
    await deleteInstance(id);
    await refresh();
  }

  const filteredVersions = (versions ?? []).filter(
    (v) =>
      (showSnapshots || v.kind === "release") && v.id.toLowerCase().includes(search.toLowerCase()),
  );

  const visibleInstances = instances.map((i) =>
    completedIds.has(i.id) ? { ...i, installed: true } : i,
  );
  const previousView = getPreviousView(view, pickedLoader);
  const stepLabel = [
    view !== "pick-loader" && LOADERS.find((l) => l.id === pickedLoader)?.label,
    (view === "pick-loader-version" || view === "name") && pickedVersion,
    STEP_LABEL[view],
  ]
    .filter(Boolean)
    .join(" · ");
  if (!loaded) return null;

  return (
    <PageScene>
      <div className="library">
        {view !== "grid" && (
          <div className="library__wizard">
            <BackButton label={BACK_LABEL[previousView]} onClick={() => setView(previousView)} />
            <div>
              <span className="library__wizard-title">Nueva instancia</span>
              <span className="library__wizard-step">{stepLabel}</span>
            </div>
          </div>
        )}

        <PageHeader
          eyebrow="Biblioteca"
          title="Tus instancias"
          subtitle="Crea y gestiona tus instancias de Minecraft."
          actions={
            view === "grid" && instances.length > 0 ? (
              <Button variant="primary" onClick={openCreate}>
                + Nueva instancia
              </Button>
            ) : undefined
          }
        />
        {versionsError && <p role="alert">{versionsError}</p>}
        {view === "grid" && (
          <InstanceTransfer
            instances={visibleInstances}
            downloadingId={downloadingId}
            isRunning={isRunning}
            onImported={async (instance, prepare) => {
              await refresh();
              if (prepare && !downloadingId) await handleDownload(instance);
            }}
          />
        )}
        {view === "grid" && (
          <GridView
            instances={visibleInstances}
            onNew={openCreate}
            onDownload={handleDownload}
            onPlay={play}
            onDelete={handleDelete}
            downloadingId={downloadingId}
            progress={progress}
            percent={percent}
            errorInstanceId={errorInstanceId}
            downloadError={downloadError}
            downloadJavaMissing={downloadJavaMissing}
            installingJava={installingJava}
            onInstallJavaAndRetry={handleInstallJavaAndRetry}
            isRunning={isRunning}
            isLaunching={isLaunching}
            onOpenConsole={setActiveConsoleId}
          />
        )}

        {view === "pick-loader" && (
          <div className="library__step">
            <p className="library__step-hint">¿Qué tipo de instancia quieres crear?</p>

            <div className="library__loaders">
              {LOADERS.map((l) => (
                <button
                  key={l.id}
                  type="button"
                  className="library__loader-card"
                  disabled={!l.available}
                  onClick={() => l.available && pickLoader(l.id)}
                >
                  <span className="library__loader-card-name">
                    {l.label}
                    {!l.available && (
                      <span className="library__loader-card-soon">Próximamente</span>
                    )}
                  </span>
                  <span className="library__loader-card-desc">{l.description}</span>
                </button>
              ))}
            </div>
          </div>
        )}

        {view === "pick-version" && (
          <div className="library__step">
            <p className="library__step-hint">
              Elige la versión de Minecraft para tu instancia de{" "}
              <strong>{LOADERS.find((l) => l.id === pickedLoader)?.label}</strong>.
            </p>

            <div className="library__search">
              <SearchIcon />
              <input
                type="text"
                placeholder="Filtrar versiones…"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                autoFocus
              />
            </div>

            <label
              style={{
                display: "flex",
                alignItems: "center",
                gap: 8,
                fontSize: "var(--text-sm)",
                color: "var(--text-secondary)",
              }}
            >
              <input
                type="checkbox"
                checked={showSnapshots}
                onChange={(e) => setShowSnapshots(e.target.checked)}
              />
              Mostrar snapshots
            </label>

            <div className="library__versions">
              {!versions && (
                <p className="library__versions-empty">Cargando versiones de Mojang…</p>
              )}
              {downloadError && !versions && (
                <p className="library__versions-empty">{downloadError}</p>
              )}
              {versions &&
                filteredVersions.slice(0, 60).map((v) => (
                  <button
                    key={v.id}
                    type="button"
                    className="library__version-row"
                    onClick={() => pickVersion(v.id)}
                  >
                    <span className="library__version-id">{v.id}</span>
                    {v.kind !== "release" && <span className="library__version-tag">{v.kind}</span>}
                    <ChevronIcon />
                  </button>
                ))}
              {versions && filteredVersions.length === 0 && (
                <p className="library__versions-empty">No hay versiones que coincidan.</p>
              )}
            </div>
          </div>
        )}

        {view === "pick-loader-version" && (
          <div className="library__step">
            <p className="library__step-hint">
              Elige la versión de{" "}
              <strong>{LOADERS.find((l) => l.id === pickedLoader)?.label}</strong> para{" "}
              {pickedVersion}.
            </p>

            {!loaderVersions && !loaderVersionsError && (
              <p className="library__versions-empty">Consultando Fabric Meta…</p>
            )}
            {loaderVersionsError && (
              <p className="library__versions-empty">{loaderVersionsError}</p>
            )}

            {loaderVersions && (
              <>
                <div className="library__versions">
                  {loaderVersions.slice(0, 60).map((v) => (
                    <button
                      key={v.version}
                      type="button"
                      className={`library__version-row ${pickedLoaderVersion === v.version ? "library__version-row--active" : ""}`}
                      onClick={() => setPickedLoaderVersion(v.version)}
                    >
                      <span className="library__version-id">{v.version}</span>
                      {!v.stable && <span className="library__version-tag">beta</span>}
                      {pickedLoaderVersion === v.version && (
                        <span className="library__version-tag library__version-tag--active">
                          elegida
                        </span>
                      )}
                    </button>
                  ))}
                </div>

                <div className="library__config-actions">
                  <Button
                    variant="primary"
                    onClick={() => setView("name")}
                    disabled={!pickedLoaderVersion}
                  >
                    Continuar
                  </Button>
                </div>
              </>
            )}
          </div>
        )}

        {view === "name" && (
          <div className="library__step library__step--configure">
            <p className="library__step-hint">
              Ponle un nombre a tu instancia <strong>{pickedVersion}</strong>.
            </p>
            <div className="library__config-form">
              <label className="library__field">
                <span>Nombre de la instancia</span>
                <input
                  type="text"
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  maxLength={48}
                  autoFocus
                />
              </label>
              <div className="library__config-actions">
                <Button variant="primary" onClick={handleCreate} disabled={!name.trim()}>
                  Crear instancia
                </Button>
              </div>
            </div>
          </div>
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

function ChevronIcon() {
  return (
    <svg
      width="14"
      height="14"
      viewBox="0 0 24 24"
      fill="none"
      style={{ marginLeft: "auto", opacity: 0.4 }}
    >
      <path
        d="M9 18l6-6-6-6"
        stroke="currentColor"
        strokeWidth="1.8"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}
