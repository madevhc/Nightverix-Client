import { Link } from "react-router-dom";
import { Button } from "../ui/Button";
import { Card } from "../ui/Card";
import { DownloadProgress, Instance, openInstanceFolder } from "../../api";
import { LOADER_LABEL, LOADER_BADGE_STYLE } from "../../lib/loaders";
import { STAGE_LABEL } from "../../routes/Library";

export function GridView({
  instances,
  onNew,
  onDownload,
  onPlay,
  onDelete,
  downloadingId,
  progress,
  percent,
  errorInstanceId,
  downloadError,
  downloadJavaMissing,
  installingJava,
  onInstallJavaAndRetry,
  isRunning,
  isLaunching,
  onOpenConsole,
}: {
  instances: Instance[];
  onNew: () => void;
  onDownload: (i: Instance) => void;
  onPlay: (i: Instance) => void;
  onDelete: (id: string) => void;
  downloadingId: string | null;
  progress: DownloadProgress | null;
  percent: number;
  errorInstanceId: string | null;
  downloadError: string | null;
  downloadJavaMissing: { instanceId: string; major: number } | null;
  installingJava: boolean;
  onInstallJavaAndRetry: (i: Instance) => void;
  isRunning: (id: string) => boolean;
  isLaunching: (id: string) => boolean;
  onOpenConsole: (id: string) => void;
}) {
  if (instances.length === 0) {
    return (
      <div className="library__empty">
        <div className="library__empty-icon">
          <LayersIconBig />
        </div>
        <h2>Sin instancias todavía</h2>
        <p>Crea tu primera instancia eligiendo una versión de Minecraft.</p>
        <Button variant="primary" onClick={onNew}>
          + Nueva instancia
        </Button>
      </div>
    );
  }

  return (
    <div className="library__grid">
      {instances.map((inst) => {
        const isDownloading = downloadingId === inst.id;
        const playing = isRunning(inst.id);
        const launching = isLaunching(inst.id);
        const pct = percent;
        const javaMissingHere =
          downloadJavaMissing?.instanceId === inst.id ? downloadJavaMissing : null;

        return (
          <Card key={inst.id} className="library__card">
            <div className="library__card-loader">
              <span
                className="library__badge"
                style={LOADER_BADGE_STYLE[inst.loader] ?? LOADER_BADGE_STYLE.vanilla}
              >
                {LOADER_LABEL[inst.loader] ?? "Vanilla"}
              </span>
            </div>
            <div className="library__card-info">
              <span className="library__card-name">{inst.name}</span>
              <span className="library__card-meta">{inst.versionId}</span>
            </div>

            {isDownloading && progress && (
              <div className="progress">
                <div className="progress__label">
                  <span>{STAGE_LABEL[progress.stage]}</span>
                  <span>{progress.stage !== "java" ? `${pct}% aprox.` : ""}</span>
                </div>
                <div className="progress__track">
                  <div className="progress__fill" style={{ width: `${pct}%` }} />
                </div>
                <span className="progress__detail">{progress.detail}</span>
              </div>
            )}

            {!isDownloading && javaMissingHere && (
              <div className="library__java-prompt">
                <span>{downloadError}</span>
                {installingJava ? (
                  <span className="library__java-status">
                    Instalando Java {javaMissingHere.major}…
                  </span>
                ) : (
                  <Button variant="secondary" size="sm" onClick={() => onInstallJavaAndRetry(inst)}>
                    Instalar Java {javaMissingHere.major} automáticamente
                  </Button>
                )}
              </div>
            )}

            {!isDownloading && downloadError && errorInstanceId === inst.id && !javaMissingHere && (
              <p
                className="library__versions-empty"
                style={{ padding: 0, fontSize: "var(--text-xs)" }}
              >
                {downloadError}
              </p>
            )}

            <div className="library__card-actions">
              {isDownloading && (
                <Button variant="secondary" size="sm" disabled>
                  {installingJava ? "Instalando Java…" : "Descargando…"}
                </Button>
              )}
              {!inst.installed && !isDownloading && (
                <Button
                  variant="primary"
                  size="sm"
                  onClick={() => onDownload(inst)}
                  disabled={downloadingId !== null}
                >
                  ⬇ Descargar
                </Button>
              )}
              {inst.installed && !playing && !launching && !isDownloading && (
                <Button variant="primary" size="sm" onClick={() => onPlay(inst)}>
                  ▶ Jugar
                </Button>
              )}
              {inst.installed && launching && (
                <Button variant="primary" size="sm" loading>
                  Iniciando…
                </Button>
              )}
              {inst.installed && playing && (
                <Button variant="secondary" size="sm" onClick={() => onOpenConsole(inst.id)}>
                  Jugando… ver consola
                </Button>
              )}
              {inst.installed && inst.loader !== "vanilla" && (
                <Link to={`/mods?instance=${inst.id}`} className="btn btn--ghost btn--sm">
                  Mods
                </Link>
              )}
              {inst.installed && (
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => openInstanceFolder(inst.id)}
                  title="Abrir carpeta de la instancia"
                >
                  <FolderIcon />
                </Button>
              )}
              <Button
                variant="ghost"
                size="sm"
                onClick={() => onDelete(inst.id)}
                disabled={isDownloading || playing}
              >
                ✕
              </Button>
            </div>
          </Card>
        );
      })}

      <button type="button" className="library__card-new" onClick={onNew}>
        <span className="library__card-new-icon">+</span>
        <span>Nueva instancia</span>
      </button>
    </div>
  );
}

function LayersIconBig() {
  return (
    <svg width="28" height="28" viewBox="0 0 24 24" fill="none">
      <path
        d="M12 4 4 8.5 12 13l8-4.5L12 4Z"
        stroke="currentColor"
        strokeWidth="1.5"
        strokeLinejoin="round"
      />
      <path
        d="M4 12.5 12 17l8-4.5"
        stroke="currentColor"
        strokeWidth="1.5"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <path
        d="M4 16.5 12 21l8-4.5"
        stroke="currentColor"
        strokeWidth="1.5"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}

function FolderIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
      <path
        d="M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7Z"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinejoin="round"
      />
    </svg>
  );
}
