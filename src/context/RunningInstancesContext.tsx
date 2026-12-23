import { ReactNode, createContext, useContext, useEffect, useRef, useState } from "react";
import {
  DownloadProgress,
  Instance,
  JavaMissingInfo,
  RunningInstanceInfo,
  installJava,
  getAppSettings,
  LauncherAppSettings,
  onAppSettingsChanged,
  windowControls,
  launchInstance,
  listRunningInstances,
  onDownloadProgress,
  onGameExit,
  onGameLog,
  onInstancesChanged,
  parseJavaMissing,
} from "../api";
import { showDesktopNotification } from "../lib/desktopNotifications";
import { isInstanceId } from "../lib/consoleIds";
import {
  readConsoleOnLaunchPreference,
  saveConsoleOnLaunchPreference,
} from "../lib/consolePreferences";

interface JavaMissingState extends JavaMissingInfo {
  instanceId: string;
}

interface RunningInstancesValue {
  running: RunningInstanceInfo[];
  consoleLines: Record<string, string[]>;
  activeConsoleId: string | null;
  setActiveConsoleId: (id: string | null) => void;
  showConsoleOnLaunch: boolean;
  setShowConsoleOnLaunch: (enabled: boolean) => void;
  isRunning: (instanceId: string) => boolean;
  isLaunching: (instanceId: string) => boolean;
  play: (
    instance: Instance,
    useNightverixUi?: boolean,
    useNightverixRuntime?: boolean,
  ) => Promise<void>;
  javaMissing: JavaMissingState | null;
  javaInstallProgress: DownloadProgress | null;
  installingJava: boolean;
  installMissingJava: (instance: Instance) => Promise<void>;
}

const RunningInstancesContext = createContext<RunningInstancesValue | null>(null);

function hasGameWindowStarted(line: string): boolean {
  return line.includes("Backend library:") || line.includes("Setting user:");
}

function consoleLevel(line: string): "debug" | "info" | "warn" {
  const upper = line.toUpperCase();
  if (
    upper.includes("[ERROR]") ||
    upper.includes("[WARN]") ||
    upper.includes("EXCEPTION") ||
    upper.includes("CRASH")
  )
    return "warn";
  if (upper.includes("[DEBUG]") || upper.includes("[TRACE]")) return "debug";
  return "info";
}

function shouldKeepConsoleLine(line: string, configured: LauncherAppSettings["logLevel"]): boolean {
  const level = consoleLevel(line);
  return configured === "debug" || (configured === "info" ? level !== "debug" : level === "warn");
}

function redactStreamerLine(line: string): string {
  return line
    .replace(/\b(?:\d{1,3}\.){3}\d{1,3}(?::\d{1,5})?\b/g, "[IP OCULTA]")
    .replace(/\b(?:[a-z0-9-]+\.)+[a-z]{2,}(?::\d{1,5})?\b/gi, "[SERVIDOR OCULTO]");
}

export function RunningInstancesProvider({ children }: { children: ReactNode }) {
  const [running, setRunning] = useState<RunningInstanceInfo[]>([]);
  const [consoleLines, setConsoleLines] = useState<Record<string, string[]>>({});
  const [activeConsoleId, setActiveConsoleId] = useState<string | null>(null);
  const [showConsoleOnLaunch, setShowConsoleOnLaunchState] = useState(
    readConsoleOnLaunchPreference,
  );
  const [launchingInstanceIds, setLaunchingInstanceIds] = useState<string[]>([]);
  const [javaMissing, setJavaMissing] = useState<JavaMissingState | null>(null);
  const [javaInstallProgress, setJavaInstallProgress] = useState<DownloadProgress | null>(null);
  const [installingJava, setInstallingJava] = useState(false);
  const lastUseNightverixUiRef = useRef(false);
  const lastUseNightverixRuntimeRef = useRef(false);
  const launchTimersRef = useRef(new Map<string, ReturnType<typeof setTimeout>>());
  const appSettingsRef = useRef<LauncherAppSettings | null>(null);

  function finishLaunching(instanceId: string, gameWindowReady = false) {
    const timer = launchTimersRef.current.get(instanceId);
    if (timer) clearTimeout(timer);
    launchTimersRef.current.delete(instanceId);
    setLaunchingInstanceIds((ids) => ids.filter((id) => id !== instanceId));
    if (gameWindowReady && appSettingsRef.current?.notifyOnGameReady) {
      showDesktopNotification("Minecraft está listo", "La ventana del juego terminó de cargar.");
    }
  }

  function startLaunching(instanceId: string) {
    setLaunchingInstanceIds((ids) => (ids.includes(instanceId) ? ids : [...ids, instanceId]));
    const oldTimer = launchTimersRef.current.get(instanceId);
    if (oldTimer) clearTimeout(oldTimer);
    launchTimersRef.current.set(
      instanceId,
      setTimeout(() => finishLaunching(instanceId), 45_000),
    );
  }

  async function refresh() {
    setRunning(await listRunningInstances());
  }

  useEffect(() => {
    refresh();
    getAppSettings()
      .then((settings) => {
        appSettingsRef.current = settings;
      })
      .catch(() => {});
    const stopWatchingSettings = onAppSettingsChanged((settings) => {
      appSettingsRef.current = settings;
    });

    const unlistenLog = onGameLog(({ instanceId, line }) => {
      if (!isInstanceId(instanceId) || !line) return;
      if (hasGameWindowStarted(line)) finishLaunching(instanceId, true);
      const settings = appSettingsRef.current;
      if (settings && !shouldKeepConsoleLine(line, settings.logLevel)) return;
      const visibleLine = settings?.streamerMode ? redactStreamerLine(line) : line;
      setConsoleLines((prev) => {
        const existing = prev[instanceId] ?? [];
        const next =
          existing.length > 500
            ? [...existing.slice(-500), visibleLine]
            : [...existing, visibleLine];
        return { ...prev, [instanceId]: next };
      });
    });
    const unlistenExit = onGameExit(({ instanceId, code }) => {
      finishLaunching(instanceId);
      setConsoleLines((prev) => ({
        ...prev,
        [instanceId]: [
          ...(prev[instanceId] ?? []),
          `[nightverix] el juego se cerró (código ${code}).`,
        ],
      }));
      if (code !== 0) {
        getAppSettings()
          .then((s) => {
            if (s.autoOpenConsoleOnCrash) {
              setActiveConsoleId(instanceId);
            }
          })
          .catch(() => {});
      }
      refresh();
    });
    const unlistenChanged = onInstancesChanged(() => refresh());
    const unlistenProgress = onDownloadProgress((p) => {
      if (p.stage === "java") setJavaInstallProgress(p);
    });

    return () => {
      unlistenLog.then((f) => f());
      unlistenExit.then((f) => f());
      unlistenChanged.then((f) => f());
      unlistenProgress.then((f) => f());
      stopWatchingSettings();
      for (const timer of launchTimersRef.current.values()) clearTimeout(timer);
      launchTimersRef.current.clear();
    };
  }, []);

  useEffect(() => {
    setConsoleLines((prev) => {
      const invalidIds = Object.keys(prev).filter((id) => !isInstanceId(id));
      if (invalidIds.length === 0) return prev;
      const next = { ...prev };
      for (const id of invalidIds) delete next[id];
      return next;
    });
  }, [consoleLines]);

  function isRunning(instanceId: string) {
    return running.some((r) => r.instanceId === instanceId);
  }

  function isLaunching(instanceId: string) {
    return launchingInstanceIds.includes(instanceId);
  }

  function setShowConsoleOnLaunch(enabled: boolean) {
    setShowConsoleOnLaunchState(enabled);
    saveConsoleOnLaunchPreference(enabled);
  }

  async function play(
    instance: Instance,
    useNightverixUi: boolean = false,
    useNightverixRuntime: boolean = false,
  ) {
    if (isLaunching(instance.id)) return;
    lastUseNightverixUiRef.current = useNightverixUi;
    lastUseNightverixRuntimeRef.current = useNightverixRuntime;
    startLaunching(instance.id);
    setConsoleLines((prev) => ({ ...prev, [instance.id]: [] }));
    setActiveConsoleId(showConsoleOnLaunch ? instance.id : null);
    setJavaMissing(null);
    try {
      await launchInstance(instance.id, useNightverixUi, useNightverixRuntime);
      await refresh();
      getAppSettings()
        .then((appSettings) => {
          if (appSettings.window.launcherBehavior === "minimize") {
            windowControls.minimize().catch(() => {});
          } else if (appSettings.window.launcherBehavior === "background") {
            windowControls.hide().catch(() => {});
          } else if (appSettings.window.launcherBehavior === "close") {
            import("../api").then(({ quitApplication }) => quitApplication().catch(() => {}));
          }
        })
        .catch(() => {});
    } catch (err) {
      finishLaunching(instance.id);
      const javaInfo = parseJavaMissing(String(err));
      if (javaInfo) {
        setJavaMissing({ ...javaInfo, instanceId: instance.id });
        setConsoleLines((prev) => ({
          ...prev,
          [instance.id]: [...(prev[instance.id] ?? []), `[nightverix] ${javaInfo.message}`],
        }));
      } else {
        setConsoleLines((prev) => ({
          ...prev,
          [instance.id]: [...(prev[instance.id] ?? []), `[nightverix] error: ${String(err)}`],
        }));
      }
    }
  }

  async function installMissingJava(instance: Instance) {
    const pending = javaMissing;
    if (!pending || pending.instanceId !== instance.id) return;
    setInstallingJava(true);
    setJavaInstallProgress(null);
    try {
      await installJava(pending.major);
      setJavaMissing(null);
      setConsoleLines((prev) => ({
        ...prev,
        [instance.id]: [
          ...(prev[instance.id] ?? []),
          `[nightverix] Java ${pending.major} instalado — reintentando…`,
        ],
      }));
      await play(instance, lastUseNightverixUiRef.current, lastUseNightverixRuntimeRef.current);
    } catch (err) {
      setConsoleLines((prev) => ({
        ...prev,
        [instance.id]: [
          ...(prev[instance.id] ?? []),
          `[nightverix] no se pudo instalar Java automáticamente: ${String(err)}`,
        ],
      }));
    } finally {
      setInstallingJava(false);
      setJavaInstallProgress(null);
    }
  }

  return (
    <RunningInstancesContext.Provider
      value={{
        running,
        consoleLines,
        activeConsoleId,
        setActiveConsoleId,
        showConsoleOnLaunch,
        setShowConsoleOnLaunch,
        isRunning,
        isLaunching,
        play,
        javaMissing,
        javaInstallProgress,
        installingJava,
        installMissingJava,
      }}
    >
      {children}
    </RunningInstancesContext.Provider>
  );
}

export function useRunningInstances(): RunningInstancesValue {
  const ctx = useContext(RunningInstancesContext);
  if (!ctx) {
    throw new Error("useRunningInstances debe usarse dentro de <RunningInstancesProvider>");
  }
  return ctx;
}
