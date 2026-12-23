import { FormEvent, useEffect, useMemo, useRef, useState } from "react";
import { writeText } from "@tauri-apps/plugin-clipboard-manager";
import { getCurrentWindow } from "@tauri-apps/api/window";
import {
  DeveloperLogEntry,
  DeveloperSnapshot,
  exportDeveloperReport,
  getDeveloperSnapshot,
  openDeveloperReport,
  runDeveloperCommand,
} from "../api";
import "./DeveloperWindow.css";

type Filter = "all" | "warn" | "error";

export function DeveloperWindow() {
  const [snapshot, setSnapshot] = useState<DeveloperSnapshot | null>(null);
  const [filter, setFilter] = useState<Filter>("all");
  const [command, setCommand] = useState("");
  const [commandOutput, setCommandOutput] = useState("");
  const [exportedPath, setExportedPath] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const logEndRef = useRef<HTMLDivElement>(null);

  async function refresh() {
    try {
      setSnapshot(await getDeveloperSnapshot());
      setError(null);
    } catch (reason) {
      setError(`No se pudo leer el diagnóstico: ${String(reason)}`);
    }
  }

  useEffect(() => {
    void refresh();
    const interval = window.setInterval(() => void refresh(), 1_500);
    return () => window.clearInterval(interval);
  }, []);

  const visibleLogs = useMemo(() => {
    const logs = snapshot?.logs ?? [];
    return filter === "all" ? logs : logs.filter((entry) => entry.level === filter);
  }, [filter, snapshot]);

  useEffect(() => {
    logEndRef.current?.scrollIntoView({ block: "end" });
  }, [visibleLogs.length]);

  async function handleCommand(event: FormEvent) {
    event.preventDefault();
    if (!command.trim()) return;
    try {
      const result = await runDeveloperCommand(command);
      setCommandOutput(result.output);
      setCommand("");
      await refresh();
    } catch (reason) {
      setCommandOutput(`Error al ejecutar el comando: ${String(reason)}`);
    }
  }

  async function handleExport() {
    try {
      const path = await exportDeveloperReport();
      setExportedPath(path);
      await refresh();
    } catch (reason) {
      setError(`No se pudo exportar el informe: ${String(reason)}`);
    }
  }

  async function handleCopy() {
    const text = buildCopyText(snapshot, visibleLogs, commandOutput);
    try {
      await writeText(text);
    } catch (reason) {
      setError(`No se pudo copiar el diagnóstico: ${String(reason)}`);
    }
  }

  return (
    <div className="developer-window">
      <header className="developer-window__header" data-tauri-drag-region>
        <div data-tauri-drag-region>
          <span className="developer-window__eyebrow">Nightverix Client @MA_DEV</span>
          <h1 data-tauri-drag-region>Developer Console</h1>
        </div>
        <button
          type="button"
          className="developer-window__close"
          onClick={() => void getCurrentWindow().close()}
          aria-label="Cerrar"
        >
          ×
        </button>
      </header>

      <section className="developer-window__summary">
        <Summary label="Versión" value={snapshot ? `v${snapshot.appVersion}` : "…"} />
        <Summary label="Java activo" value={String(snapshot?.runningInstances.length ?? 0)} />
        <Summary
          label="Warnings"
          value={String(snapshot?.logs.filter((entry) => entry.level === "warn").length ?? 0)}
        />
        <Summary
          label="Errores"
          value={String(snapshot?.logs.filter((entry) => entry.level === "error").length ?? 0)}
          tone="error"
        />
      </section>

      <div className="developer-window__toolbar">
        <div className="developer-window__filters" role="group" aria-label="Filtrar registros">
          {(["all", "warn", "error"] as const).map((item) => (
            <button
              key={item}
              type="button"
              data-active={filter === item}
              onClick={() => setFilter(item)}
            >
              {item === "all" ? "Todo" : item === "warn" ? "Warnings" : "Errores"}
            </button>
          ))}
        </div>
        <div className="developer-window__utility-actions">
          <button type="button" onClick={() => void handleCopy()}>
            Copiar todo
          </button>
          <button type="button" onClick={() => void handleExport()}>
            Exportar .txt
          </button>
        </div>
      </div>

      {error && (
        <p className="developer-window__error" role="alert">
          {error}
        </p>
      )}
      {exportedPath && (
        <p className="developer-window__export">
          Informe guardado:{" "}
          <button type="button" onClick={() => void openDeveloperReport(exportedPath)}>
            {exportedPath}
          </button>
        </p>
      )}

      <section className="developer-window__log" aria-label="Registros de diagnóstico">
        {visibleLogs.length === 0 ? (
          <p className="developer-window__empty">Aún no hay registros para este filtro.</p>
        ) : (
          visibleLogs.map((entry, index) => (
            <LogEntry key={`${entry.timestamp}-${index}`} entry={entry} />
          ))
        )}
        <div ref={logEndRef} />
      </section>

      <section className="developer-window__command">
        <span className="developer-window__command-label">
          Comandos seguros · escribe <code>help</code> para ver la ayuda
        </span>
        <form onSubmit={handleCommand}>
          <span aria-hidden="true">›</span>
          <input
            value={command}
            onChange={(event) => setCommand(event.target.value)}
            placeholder="status"
            autoComplete="off"
            spellCheck={false}
            aria-label="Comando de desarrollo"
          />
          <button type="submit">Ejecutar</button>
        </form>
        {commandOutput && <pre className="developer-window__command-output">{commandOutput}</pre>}
      </section>
    </div>
  );
}

function Summary({ label, value, tone }: { label: string; value: string; tone?: "error" }) {
  return (
    <div className="developer-window__summary-item" data-tone={tone}>
      <span>{label}</span>
      <strong>{value}</strong>
    </div>
  );
}

function LogEntry({ entry }: { entry: DeveloperLogEntry }) {
  const time = new Date(entry.timestamp * 1000).toLocaleTimeString("es-ES", { hour12: false });
  return (
    <article className="developer-window__entry" data-level={entry.level}>
      <span className="developer-window__time">{time}</span>
      <span className="developer-window__level">{entry.level.toUpperCase()}</span>
      <span className="developer-window__source">{entry.source}</span>
      <pre>{entry.message}</pre>
    </article>
  );
}

function buildCopyText(
  snapshot: DeveloperSnapshot | null,
  logs: DeveloperLogEntry[],
  commandOutput: string,
): string {
  const heading = [
    "Nightverix Client — Diagnóstico",
    `Versión: ${snapshot?.appVersion ?? "desconocida"}`,
    `Instancias Java activas: ${snapshot?.runningInstances.length ?? 0}`,
    "",
    "===== REGISTROS =====",
  ];
  const lines = logs.map(
    (entry) =>
      `[${new Date(entry.timestamp * 1000).toISOString()}] [${entry.level.toUpperCase()}] [${entry.source}] ${entry.message}`,
  );
  return [
    ...heading,
    ...lines,
    commandOutput ? `\n===== ÚLTIMO COMANDO =====\n${commandOutput}` : "",
  ].join("\n");
}
