import { createContext, ReactNode, useContext, useRef, useState } from "react";
import {
  DownloadProgress,
  Instance,
  downloadInstance,
  getAppSettings,
  installJava,
  onDownloadProgress,
  parseJavaMissing,
} from "../api";
import { showDesktopNotification } from "../lib/desktopNotifications";

interface DownloadState {
  downloadingId: string | null;
  progress: DownloadProgress | null;
  percent: number;
  downloadError: string | null;
  errorInstanceId: string | null;
  downloadJavaMissing: { instanceId: string; major: number } | null;
  installingJava: boolean;
  completedIds: ReadonlySet<string>;
  revision: number;
  start: (instance: Instance) => Promise<void>;
  installAndRetry: (instance: Instance) => Promise<void>;
}

const Context = createContext<DownloadState | null>(null);

const ranges: Record<DownloadProgress["stage"], [number, number]> = {
  manifest: [0, 3],
  client: [3, 10],
  libraries: [10, 35],
  assets: [35, 90],
  fabric: [90, 99],
  forge: [90, 99],
  java: [0, 0],
  done: [100, 100],
};

export function overallDownloadPercent(p: DownloadProgress, previous: number): number {
  const [start, end] = ranges[p.stage] ?? [0, 0];
  const ratio = p.total > 0 ? Math.min(1, Math.max(0, p.current / p.total)) : 0;
  return Math.max(previous, Math.floor(start + (end - start) * ratio));
}

export function DownloadProvider({ children }: { children: ReactNode }) {
  const [downloadingId, setDownloadingId] = useState<string | null>(null);
  const [progress, setProgress] = useState<DownloadProgress | null>(null);
  const [percent, setPercent] = useState(0);
  const [downloadError, setDownloadError] = useState<string | null>(null);
  const [errorInstanceId, setErrorInstanceId] = useState<string | null>(null);
  const [downloadJavaMissing, setDownloadJavaMissing] =
    useState<DownloadState["downloadJavaMissing"]>(null);
  const [installingJava, setInstallingJava] = useState(false);
  const [revision, setRevision] = useState(0);
  const [completedIds, setCompletedIds] = useState<ReadonlySet<string>>(new Set());
  const active = useRef<string | null>(null);
  async function run(instance: Instance, javaMajor?: number) {
    if (active.current !== null) return;
    active.current = instance.id;
    setDownloadingId(instance.id);
    setProgress(null);
    setPercent(0);
    setDownloadError(null);
    setErrorInstanceId(null);
    setDownloadJavaMissing(null);
    const requestId = crypto.randomUUID();
    let phase: "java" | "instance" = javaMajor === undefined ? "instance" : "java";
    let lastStart = -1;
    let highest = 0;
    let finished = false;
    let unlisten: (() => void) | undefined;
    try {
      unlisten = await onDownloadProgress((p) => {
        if (finished) return;
        if (phase === "java") {
          if (p.stage === "java") setProgress(p);
          return;
        }
        if (p.stage === "java" || p.instanceId !== instance.id || p.requestId !== requestId) return;
        const start = (ranges[p.stage] ?? [0, 0])[0];
        if (start < lastStart) return;
        const next = overallDownloadPercent(p, 0);
        if (next < highest) return;
        lastStart = start;
        highest = next;
        setPercent(highest);
        setProgress(p);
      });
      if (javaMajor !== undefined) {
        setInstallingJava(true);
        await installJava(javaMajor);
        setInstallingJava(false);
        phase = "instance";
        setProgress(null);
      }
      await downloadInstance(instance.id, requestId);
      setCompletedIds((ids) => new Set([...ids, instance.id]));
      setPercent(100);
      getAppSettings()
        .then((settings) => {
          if (settings.notifyOnDownload)
            showDesktopNotification(
              "Descarga completada",
              `${instance.name} está lista para jugar.`,
            );
        })
        .catch(() => {});
    } catch (e) {
      const java = parseJavaMissing(String(e));
      setErrorInstanceId(instance.id);
      setDownloadError(java?.message ?? String(e));
      if (java) setDownloadJavaMissing({ instanceId: instance.id, major: java.major });
      else if (phase === "java" && javaMajor !== undefined)
        setDownloadJavaMissing({ instanceId: instance.id, major: javaMajor });
    } finally {
      finished = true;
      unlisten?.();
      active.current = null;
      setInstallingJava(false);
      setDownloadingId(null);
      setProgress(null);
      setRevision((v) => v + 1);
    }
  }
  async function start(instance: Instance) {
    await run(instance);
  }
  async function installAndRetry(instance: Instance) {
    if (downloadJavaMissing?.instanceId === instance.id)
      await run(instance, downloadJavaMissing.major);
  }
  return (
    <Context.Provider
      value={{
        downloadingId,
        progress,
        percent,
        downloadError,
        errorInstanceId,
        downloadJavaMissing,
        installingJava,
        completedIds,
        revision,
        start,
        installAndRetry,
      }}
    >
      {children}
    </Context.Provider>
  );
}

export function useDownloads() {
  const value = useContext(Context);
  if (!value) throw new Error("Falta DownloadProvider");
  return value;
}
