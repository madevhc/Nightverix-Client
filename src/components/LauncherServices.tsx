import { useEffect, useRef, useState } from "react";
import { invoke } from "@tauri-apps/api/core";
import { listen } from "@tauri-apps/api/event";
import { Button } from "./ui/Button";
import { useRunningInstances } from "../context/RunningInstancesContext";
import "./LauncherServices.css";

type NewsItem = { id: string; tag: string; title: string; body: string; icon: string };

type NewsResponse = { items: NewsItem[]; cached: boolean };

export function LauncherNews() {
  const [news, setNews] = useState<NewsResponse | null>(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const mounted = useRef(false);
  const pending = useRef(false);
  async function refresh() {
    if (pending.current) return;
    pending.current = true;
    setLoading(true);
    try {
      const result = await invoke<NewsResponse>("get_launcher_news");
      if (mounted.current) {
        setNews(result);
        setError("");
      }
    } catch (err) {
      if (mounted.current) setError(String(err));
    } finally {
      pending.current = false;
      if (mounted.current) setLoading(false);
    }
  }
  useEffect(() => {
    mounted.current = true;
    void refresh();
    const timer = setInterval(() => void refresh(), 5 * 60_000);
    return () => {
      mounted.current = false;
      clearInterval(timer);
    };
  }, []);
  return (
    <>
      <div className="launcher-section-heading">
        <h2>Noticias</h2>
        <Button
          size="sm"
          variant="ghost"
          disabled={loading}
          onClick={() => void refresh()}
          aria-label="Actualizar noticias"
        >
          ↻
        </Button>
      </div>
      {loading && !news && <p role="status">Cargando noticias…</p>}
      {error && (
        <p role="status" className="launcher-service-hint">
          {error}
        </p>
      )}
      {news?.cached && (
        <p className="launcher-service-hint">
          Sin conexión a noticias. Mostrando la última copia guardada.
        </p>
      )}
      {news && news.items.length === 0 && <p>Todavía no hay noticias publicadas.</p>}
      <div className="news-list">
        {news?.items.map((item) => (
          <article className="news-item" key={item.id}>
            <div className="news-item__thumb" aria-hidden="true">
              {
                ({ news: "▤", account: "♙", bolt: "ϟ", puzzle: "◇" } as Record<string, string>)[
                  item.icon
                ]
              }
            </div>
            <div>
              <span className="news-item__tag">{item.tag}</span>
              <h3>{item.title}</h3>
              <p>{item.body}</p>
            </div>
          </article>
        ))}
      </div>
    </>
  );
}

type UpdateInfo = { version: string; notes: string; canInstall: boolean };

type Progress = { downloaded: number; total: number | null; stage: string };

export function LauncherUpdate() {
  const { running } = useRunningInstances();
  const [expanded, setExpanded] = useState(false);
  const [update, setUpdate] = useState<UpdateInfo | null>(null);
  const [status, setStatus] = useState("");
  const [checking, setChecking] = useState(false);
  const [installing, setInstalling] = useState(false);
  const [progress, setProgress] = useState<Progress | null>(null);
  const [error, setError] = useState("");
  const busy = useRef(false);
  const mounted = useRef(false);

  async function check() {
    if (busy.current) return;
    busy.current = true;
    setChecking(true);
    setError("");
    setStatus("");
    setUpdate(null);
    try {
      const result = await invoke<UpdateInfo | null>("check_launcher_update");
      if (mounted.current) {
        setUpdate(result);
        if (result) setExpanded(true);
        setStatus(result ? `Disponible: ${result.version}` : "Estás al día.");
      }
    } catch (err) {
      if (mounted.current) setError(String(err));
    } finally {
      busy.current = false;
      if (mounted.current) setChecking(false);
    }
  }
  useEffect(() => {
    mounted.current = true;
    const unlisten = listen<Progress>("launcher-update-progress", (event) => {
      if (mounted.current) setProgress(event.payload);
    });
    void check();
    return () => {
      mounted.current = false;
      void unlisten.then((stop) => stop());
    };
  }, []);

  async function install() {
    if (busy.current || running.length || !update?.canInstall) return;
    busy.current = true;
    setInstalling(true);
    setError("");
    setProgress(null);
    try {
      await invoke("install_launcher_update");
    } catch (err) {
      setError(String(err));
    } finally {
      busy.current = false;
      setInstalling(false);
    }
  }

  return (
    <aside className="launcher-update-dock" aria-label="Actualizaciones del launcher">
      <Button
        size="sm"
        variant="ghost"
        className="launcher-update-dock__trigger"
        aria-label={
          installing
            ? "Actualizando launcher"
            : update
              ? `Nueva versión ${update.version} disponible`
              : "Actualizaciones"
        }
        title={
          installing
            ? "Actualizando…"
            : update
              ? `Nueva versión ${update.version}`
              : "Buscar actualizaciones"
        }
        aria-expanded={expanded}
        aria-controls="launcher-update-panel"
        onClick={() => setExpanded(!expanded)}
        icon={<RefreshIcon spinning={checking || installing} />}
      />
      {expanded && (
        <section id="launcher-update-panel" className="launcher-update">
          <div className="launcher-section-heading">
            <strong>Actualizaciones</strong>
            <Button
              size="sm"
              variant="ghost"
              disabled={checking || installing}
              onClick={() => void check()}
            >
              {checking ? "Comprobando…" : "Buscar actualizaciones"}
            </Button>
          </div>
          <span role="status">{status}</span>
          {error && <p role="alert">{error}</p>}
          {update && (
            <>
              {update.notes && (
                <details>
                  <summary>Novedades de {update.version}</summary>
                  <p className="launcher-update-notes">{update.notes}</p>
                </details>
              )}
              {update.canInstall ? (
                <>
                  <p>
                    El launcher se cerrará para actualizarse y volverá a abrirse. Tus instancias y
                    ajustes se conservarán.
                  </p>
                  {running.length > 0 && <p>Cierra Minecraft antes de actualizar.</p>}
                  <Button
                    size="sm"
                    disabled={installing || running.length > 0}
                    onClick={() => void install()}
                  >
                    {installing ? "Actualizando…" : "Descargar e instalar"}
                  </Button>
                </>
              ) : (
                <p>
                  La instalación automática solo funciona con el launcher instalado (el instalador
                  de Windows o el .deb de Ubuntu). Esta copia no se reemplazará.
                </p>
              )}
            </>
          )}
          {installing && (
            <div role="status">
              {progress?.stage === "install"
                ? "Firma verificada. Instalando…"
                : `Descargando… ${((progress?.downloaded ?? 0) / 1048576).toFixed(1)} MB`}
              <progress
                aria-label="Descarga de actualización"
                max={progress?.total ?? undefined}
                value={progress?.total ? progress.downloaded : undefined}
              />
            </div>
          )}
        </section>
      )}
    </aside>
  );
}

function RefreshIcon({ spinning }: { spinning: boolean }) {
  return (
    <svg
      className={
        spinning ? "launcher-update-icon launcher-update-icon--spinning" : "launcher-update-icon"
      }
      width="17"
      height="17"
      viewBox="0 0 24 24"
      fill="none"
      aria-hidden="true"
    >
      <path
        d="M20 11a8 8 0 0 0-14.8-4.25L3.5 9.2M4 13a8 8 0 0 0 14.8 4.25l1.7-2.45"
        stroke="currentColor"
        strokeWidth="1.8"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <path
        d="M3.5 4.7v4.5H8M20.5 19.3v-4.5H16"
        stroke="currentColor"
        strokeWidth="1.8"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}
