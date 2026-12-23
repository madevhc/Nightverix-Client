import { useEffect, useState } from "react";
import { writeText } from "@tauri-apps/plugin-clipboard-manager";
import {
  CrashReport,
  dismissCrashReport,
  getLatestCrashReport,
  onCrashReportUpdated,
  openCrashFile,
  openInBrowser,
  openInstanceFolder,
} from "../api";
import { dismissBootSplash } from "../lib/bootSplash";
import { DISCORD_URL } from "../lib/links";
import "./CrashWindow.css";

export function CrashWindow() {
  const [report, setReport] = useState<CrashReport | null>(null);
  const [copied, setCopied] = useState(false);

  async function refresh() {
    setReport(await getLatestCrashReport());
  }

  useEffect(() => {
    dismissBootSplash();
    refresh();
    const unlisten = onCrashReportUpdated(() => refresh());
    return () => {
      unlisten.then((f) => f());
    };
  }, []);

  async function handleCopy() {
    if (!report) return;
    const text =
      report.crashReportExcerpt ??
      `[Nightverix] Sin crash report. Últimas líneas del juego:\n\n${report.logTail}`;
    try {
      await writeText(text);
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    } catch {}
  }

  function handleOpenFolder() {
    if (!report) return;
    void openInstanceFolder(report.instanceId).catch(() => {});
  }

  function handleOpenFile(path: string) {
    void openCrashFile(path).catch(() => {});
  }

  function handleClose() {
    void dismissCrashReport().catch(() => {});
  }

  function handleDiscordSupport() {
    void openInBrowser(DISCORD_URL).catch(() => {});
  }

  if (!report) {
    return (
      <div className="crash-window">
        <p className="crash-window__empty">Cargando el reporte…</p>
      </div>
    );
  }

  const files: { label: string; path: string | null }[] = [
    { label: "Reporte de crash", path: report.crashReportPath },
    { label: "Registro (latest.log)", path: report.logPath },
  ];

  return (
    <div className="crash-window">
      <div className="crash-window__header">
        <div className="crash-window__icon">
          <span className="crash-window__icon-pulse" />
          <span className="crash-window__icon-pulse crash-window__icon-pulse--delay" />
          <svg className="crash-window__icon-frame" viewBox="0 0 48 48" aria-hidden="true">
            <rect x="2" y="2" width="44" height="44" rx="10" />
          </svg>
          <WarningIcon />
        </div>
        <div>
          <h1>{report.instanceName} se cerró inesperadamente</h1>
          <p>
            Código de salida <strong>{report.exitCode}</strong>
            {report.crashReportPath
              ? " — se encontró un crash report."
              : " — el juego no dejó un crash report; abajo tienes lo último que escribió."}
          </p>
        </div>
      </div>

      <div className="crash-window__files">
        <span className="crash-window__files-label">Archivos relevantes</span>
        {files.map((f) => (
          <div className="crash-window__file-row" key={f.label}>
            <span className="crash-window__file-name">{f.label}</span>
            <button
              type="button"
              className="crash-window__file-btn"
              disabled={!f.path}
              onClick={() => f.path && handleOpenFile(f.path)}
            >
              Abrir
            </button>
          </div>
        ))}
        <div className="crash-window__file-row">
          <span className="crash-window__file-name">Carpeta de la instancia</span>
          <button type="button" className="crash-window__file-btn" onClick={handleOpenFolder}>
            Abrir
          </button>
        </div>
      </div>

      <pre className="crash-window__details">
        {report.crashReportExcerpt ?? (report.logTail || "El juego se cerró sin escribir nada.")}
      </pre>

      <div className="crash-window__actions">
        <button
          type="button"
          className="crash-window__btn crash-window__btn--discord"
          onClick={handleDiscordSupport}
        >
          <DiscordIcon />
          Pedir ayuda en Discord
        </button>
        <button type="button" className="crash-window__btn" onClick={handleCopy}>
          {copied ? "Copiado ✓" : "Copiar reporte"}
        </button>
        <button
          type="button"
          className="crash-window__btn crash-window__btn--primary"
          onClick={handleClose}
        >
          Cerrar
        </button>
      </div>
    </div>
  );
}

function DiscordIcon() {
  return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor">
      <path d="M20.3 5.4A18.5 18.5 0 0 0 15.6 4a13 13 0 0 0-.6 1.2 17 17 0 0 0-5 0A13 13 0 0 0 9.4 4a18.5 18.5 0 0 0-4.7 1.4C1.7 9.4 1 13.3 1.3 17.1a18.6 18.6 0 0 0 5.6 2.8c.4-.6.9-1.3 1.2-2a12 12 0 0 1-1.9-.9l.5-.4a13.3 13.3 0 0 0 11.4 0l.5.4c-.6.3-1.3.7-1.9.9.3.7.8 1.4 1.2 2a18.5 18.5 0 0 0 5.6-2.8c.4-4.4-.7-8.3-3-11.7ZM8.8 14.7c-1 0-1.8-.9-1.8-2s.8-2 1.8-2 1.8.9 1.8 2-.8 2-1.8 2Zm6.4 0c-1 0-1.8-.9-1.8-2s.8-2 1.8-2 1.8.9 1.8 2-.8 2-1.8 2Z" />
    </svg>
  );
}

function WarningIcon() {
  return (
    <svg width="26" height="26" viewBox="0 0 24 24" fill="none" className="crash-window__icon-svg">
      <path d="M12 3 22 20H2L12 3Z" stroke="#f5a524" strokeWidth="1.6" strokeLinejoin="round" />
      <path d="M12 9.5v4.2" stroke="#f5a524" strokeWidth="1.8" strokeLinecap="round" />
      <circle cx="12" cy="16.7" r="1" fill="#f5a524" />
    </svg>
  );
}
