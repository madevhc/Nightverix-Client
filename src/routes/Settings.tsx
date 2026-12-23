import { useEffect, useRef, useState } from "react";
import { open as openFileDialog } from "@tauri-apps/plugin-dialog";
import { useTheme } from "../context/ThemeProvider";
import { useRunningInstances } from "../context/RunningInstancesContext";
import { ACCENT_PRESETS } from "../styles/tokens";
import {
  SystemInfo,
  getAppVersion,
  getDiscordPresenceEnabled,
  getPerformanceSettings,
  getSystemInfo,
  setDiscordPresenceEnabled,
  setPerformanceSettings,
  getAppSettings,
  setAppSettings,
  getDataDirectory,
  openDataDirectory,
  cleanCacheDirectory,
  cleanLogsDirectory,
  getLatestCrashReport,
  openCrashFile,
  getStorageUsage,
  type StorageUsage,
  type LauncherAppSettings,
} from "../api";
import { PageScene, PageHeader } from "../components/PageScene";
import { requestDesktopNotificationPermission } from "../lib/desktopNotifications";
import { formatBytes } from "../lib/formatBytes";
import "./Settings.css";
import {
  THEME_OPTIONS,
  PERFORMANCE_PROFILES,
  ProfileId,
  RESOLUTION_PRESETS,
  JVM_PRESETS,
  LAUNCHER_BEHAVIOR_OPTIONS,
  LOG_LEVEL_OPTIONS,
  MIN_RAM_MB,
  RAM_STEP_MB,
  MIN_CPU_PERCENT,
  ramForProfile,
  cpuForProfile,
} from "../lib/settingsOptions";
import { StorageOverview } from "../components/settings/StorageOverview";

interface PerformanceDraft {
  profile: ProfileId;
  ramMb: number;
  cpuPercent: number;
  ramMinMb: number;
  jvmPreset: string;
  customJvmArgs: string;
  customJavaPath: string;
}

export default function Settings() {
  const { mode, setMode, accentHue, setAccentHue } = useTheme();
  const { showConsoleOnLaunch, setShowConsoleOnLaunch } = useRunningInstances();
  const isCustomAccent = !ACCENT_PRESETS.some((p) => p.hue === accentHue);
  const [customOpen, setCustomOpen] = useState(false);

  const [performanceProfile, setPerformanceProfile] = useState<ProfileId>("custom");
  const [ramMb, setRamMb] = useState(4096);
  const [ramMinMb, setRamMinMb] = useState(1024);
  const [cpuPercent, setCpuPercent] = useState(100);
  const [jvmPreset, setJvmPreset] = useState("none");
  const [customJvmArgs, setCustomJvmArgs] = useState("");
  const [customJavaPath, setCustomJavaPath] = useState("");
  const [javaMode, setJavaMode] = useState<"auto" | "custom">("auto");

  const [windowWidth, setWindowWidth] = useState(1024);
  const [windowHeight, setWindowHeight] = useState(768);
  const [fullscreen, setFullscreen] = useState(false);
  const [launcherBehavior, setLauncherBehavior] = useState<
    "keep_open" | "minimize" | "background" | "close"
  >("keep_open");

  const [streamerMode, setStreamerMode] = useState(false);
  const [rememberSession, setRememberSession] = useState(true);

  const [dataDirectory, setDataDirectory] = useState("");
  const [concurrentDownloads, setConcurrentDownloads] = useState(6);
  const [cleanCacheStatus, setCleanCacheStatus] = useState<string | null>(null);
  const [cleanLogsStatus, setCleanLogsStatus] = useState<string | null>(null);
  const [isCleaningCache, setIsCleaningCache] = useState(false);
  const [isCleaningLogs, setIsCleaningLogs] = useState(false);
  const [storageUsage, setStorageUsage] = useState<StorageUsage | null>(null);
  const [storageUsageLoading, setStorageUsageLoading] = useState(false);

  const [discordEnabled, setDiscordEnabledState] = useState(true);
  const [discordShowServer, setDiscordShowServer] = useState(true);
  const [discordShowTime, setDiscordShowTime] = useState(true);
  const [notifyOnDownload, setNotifyOnDownload] = useState(true);
  const [notifyOnGameReady, setNotifyOnGameReady] = useState(true);

  const [autoOpenConsoleOnCrash, setAutoOpenConsoleOnCrash] = useState(true);
  const [logLevel, setLogLevel] = useState("info");
  const [crashReportStatus, setCrashReportStatus] = useState<string | null>(null);

  const [systemInfo, setSystemInfo] = useState<SystemInfo | null>(null);
  const [appVersion, setAppVersion] = useState<string | null>(null);

  const persistPerfTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const persistAppTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => {
    getAppVersion()
      .then(setAppVersion)
      .catch(() => setAppVersion(null));
    getSystemInfo()
      .then(setSystemInfo)
      .catch(() => setSystemInfo(null));
    getDataDirectory()
      .then(setDataDirectory)
      .catch(() => {});

    getPerformanceSettings()
      .then((saved) => {
        setPerformanceProfile((saved.profile as ProfileId) || "custom");
        setRamMb(saved.ramMb || 4096);
        setRamMinMb(saved.ramMinMb || 1024);
        setCpuPercent(saved.cpuPercent || 100);
        setJvmPreset(saved.jvmPreset || "none");
        setCustomJvmArgs(saved.customJvmArgs || "");
        setCustomJavaPath(saved.customJavaPath || "");
        setJavaMode(saved.customJavaPath && saved.customJavaPath.trim() !== "" ? "custom" : "auto");
      })
      .catch(() => {});

    getAppSettings()
      .then((settings) => {
        if (settings.window) {
          setWindowWidth(settings.window.width || 1024);
          setWindowHeight(settings.window.height || 768);
          setFullscreen(!!settings.window.fullscreen);
          setLauncherBehavior(settings.window.launcherBehavior || "keep_open");
        }
        setConcurrentDownloads(settings.concurrentDownloads ?? 6);
        setStreamerMode(!!settings.streamerMode);
        setRememberSession(settings.rememberSession ?? true);
        setDiscordShowServer(settings.discordShowServer ?? true);
        setDiscordShowTime(settings.discordShowTime ?? true);
        setNotifyOnDownload(settings.notifyOnDownload ?? true);
        setNotifyOnGameReady(settings.notifyOnGameReady ?? true);
        setAutoOpenConsoleOnCrash(settings.autoOpenConsoleOnCrash ?? true);
        setLogLevel(settings.logLevel || "info");
      })
      .catch(() => {});

    getDiscordPresenceEnabled()
      .then(setDiscordEnabledState)
      .catch(() => {});
  }, []);

  async function refreshStorageUsage() {
    setStorageUsageLoading(true);
    try {
      setStorageUsage(await getStorageUsage());
    } finally {
      setStorageUsageLoading(false);
    }
  }

  useEffect(() => {
    void refreshStorageUsage();
  }, []);

  function toggleDiscordPresence() {
    const next = !discordEnabled;
    setDiscordEnabledState(next);
    setDiscordPresenceEnabled(next).catch(() => {});
  }

  function persistPerf(changes: Partial<PerformanceDraft>) {
    const next: PerformanceDraft = {
      profile: performanceProfile,
      ramMb,
      cpuPercent,
      ramMinMb,
      jvmPreset,
      customJvmArgs,
      customJavaPath,
      ...changes,
    };
    if (persistPerfTimer.current) clearTimeout(persistPerfTimer.current);
    persistPerfTimer.current = setTimeout(() => {
      setPerformanceSettings(
        next.profile,
        next.ramMb,
        next.cpuPercent,
        next.ramMinMb,
        next.jvmPreset,
        next.customJvmArgs,
        next.customJavaPath,
      ).catch(() => {});
    }, 300);
  }

  function persistAppSettings(updates: Partial<LauncherAppSettings>) {
    if (persistAppTimer.current) clearTimeout(persistAppTimer.current);
    persistAppTimer.current = setTimeout(() => {
      const payload: LauncherAppSettings = {
        window: {
          width: updates.window?.width ?? windowWidth,
          height: updates.window?.height ?? windowHeight,
          fullscreen: updates.window?.fullscreen ?? fullscreen,
          launcherBehavior: updates.window?.launcherBehavior ?? launcherBehavior,
        },
        concurrentDownloads: updates.concurrentDownloads ?? concurrentDownloads,
        streamerMode: updates.streamerMode ?? streamerMode,
        rememberSession: updates.rememberSession ?? rememberSession,
        discordShowServer: updates.discordShowServer ?? discordShowServer,
        discordShowTime: updates.discordShowTime ?? discordShowTime,
        notifyOnDownload: updates.notifyOnDownload ?? notifyOnDownload,
        notifyOnGameReady: updates.notifyOnGameReady ?? notifyOnGameReady,
        autoOpenConsoleOnCrash: updates.autoOpenConsoleOnCrash ?? autoOpenConsoleOnCrash,
        logLevel: (updates.logLevel ?? logLevel) as "debug" | "info" | "warn",
      };
      setAppSettings(payload).catch(() => {});
    }, 300);
  }

  function selectProfile(id: ProfileId) {
    setPerformanceProfile(id);
    if (id === "custom") {
      persistPerf({ profile: id });
      return;
    }
    const nextRam = ramForProfile(id, systemInfo?.totalMemoryMb ?? ramMb);
    const nextCpu = cpuForProfile(id);
    const nextRamMin = Math.min(ramMinMb, nextRam);
    setRamMb(nextRam);
    setRamMinMb(nextRamMin);
    setCpuPercent(nextCpu);
    persistPerf({ profile: id, ramMb: nextRam, cpuPercent: nextCpu, ramMinMb: nextRamMin });
  }

  function handleRamChange(value: number) {
    setRamMb(value);
    const nextMin = Math.min(ramMinMb, value);
    setRamMinMb(nextMin);
    persistPerf({ ramMb: value, ramMinMb: nextMin });
  }

  function handleRamMinChange(value: number) {
    const clamped = Math.min(value, ramMb);
    setRamMinMb(clamped);
    persistPerf({ ramMinMb: clamped });
  }

  function handleCpuChange(value: number) {
    setCpuPercent(value);
    persistPerf({ cpuPercent: value });
  }

  function handleJvmPresetChange(preset: string) {
    setJvmPreset(preset);
    persistPerf({ jvmPreset: preset });
  }

  function handleCustomJvmArgsChange(args: string) {
    setCustomJvmArgs(args);
    persistPerf({ customJvmArgs: args });
  }

  function handleJavaModeChange(mode: "auto" | "custom") {
    setJavaMode(mode);
    const path = mode === "auto" ? "" : customJavaPath;
    setCustomJavaPath(path);
    persistPerf({ customJavaPath: path });
  }

  async function browseJavaExecutable() {
    try {
      const selected = await openFileDialog({
        title: "Seleccionar ejecutable de Java",
        multiple: false,
        filters: [{ name: "Java Executable", extensions: ["exe", "bin", "*"] }],
      });
      if (selected && typeof selected === "string") {
        setCustomJavaPath(selected);
        persistPerf({ customJavaPath: selected });
      }
    } catch {}
  }

  function applyResolutionPreset(w: number, h: number) {
    setWindowWidth(w);
    setWindowHeight(h);
    persistAppSettings({ window: { width: w, height: h, fullscreen, launcherBehavior } });
  }

  async function handleCleanCache() {
    setIsCleaningCache(true);
    try {
      const bytes = await cleanCacheDirectory();
      const mb = (bytes / (1024 * 1024)).toFixed(1);
      setCleanCacheStatus(`¡Caché liberada! (${mb} MB eliminados)`);
    } catch (err) {
      setCleanCacheStatus("No se pudo limpiar la caché.");
    } finally {
      setIsCleaningCache(false);
      void refreshStorageUsage();
      setTimeout(() => setCleanCacheStatus(null), 4000);
    }
  }

  async function handleCleanLogs() {
    setIsCleaningLogs(true);
    try {
      const count = await cleanLogsDirectory();
      setCleanLogsStatus(`¡Registros limpios! (${count} archivos eliminados)`);
    } catch (err) {
      setCleanLogsStatus("No se pudieron limpiar los registros.");
    } finally {
      setIsCleaningLogs(false);
      void refreshStorageUsage();
      setTimeout(() => setCleanLogsStatus(null), 4000);
    }
  }

  async function handleInspectLatestCrash() {
    try {
      const report = await getLatestCrashReport();
      if (!report) {
        setCrashReportStatus("No se encontraron reportes de fallo recientes.");
        setTimeout(() => setCrashReportStatus(null), 3500);
        return;
      }
      if (report.crashReportPath) {
        await openCrashFile(report.crashReportPath);
      } else if (report.logPath) {
        await openCrashFile(report.logPath);
      } else {
        setCrashReportStatus(`Último crash: ${report.instanceName} (código ${report.exitCode})`);
      }
    } catch {
      setCrashReportStatus("No se pudo abrir el reporte.");
      setTimeout(() => setCrashReportStatus(null), 3500);
    }
  }

  const isCustomProfile = performanceProfile === "custom";
  const maxRamMb = systemInfo?.totalMemoryMb ?? Math.max(ramMb, 8192);
  const activeCores = systemInfo
    ? Math.max(1, Math.round((systemInfo.cpuCores * cpuPercent) / 100))
    : null;

  const currentPresetMatch = RESOLUTION_PRESETS.find(
    (p) => p.width === windowWidth && p.height === windowHeight,
  );

  return (
    <PageScene>
      <div className="settings">
        <PageHeader
          eyebrow="Ajustes"
          title="Configuración de Nightverix"
          subtitle="Ajusta el rendimiento del juego, gráficos, descargas, integraciones y privacidad."
        />

        <section className="settings__section">
          <h2>Apariencia</h2>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Tema</span>
              <span className="settings__row-hint">Oscuro por defecto.</span>
            </div>
            <div className="settings__segmented" role="radiogroup" aria-label="Tema">
              {THEME_OPTIONS.map((option) => (
                <button
                  key={option.value}
                  type="button"
                  role="radio"
                  aria-checked={mode === option.value}
                  data-active={mode === option.value}
                  onClick={() => setMode(option.value)}
                >
                  {option.label}
                </button>
              ))}
            </div>
          </div>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Color de acento</span>
              <span className="settings__row-hint">
                Un único color de acento en toda la interfaz.
              </span>
            </div>
            <div className="settings__accent-picker">
              <div className="settings__swatches" role="radiogroup" aria-label="Color de acento">
                {ACCENT_PRESETS.map((preset) => (
                  <button
                    key={preset.hue}
                    type="button"
                    role="radio"
                    aria-checked={accentHue === preset.hue}
                    aria-label={preset.name}
                    title={preset.name}
                    data-active={accentHue === preset.hue}
                    className="settings__swatch"
                    style={{ ["--swatch-color" as string]: `hsl(${preset.hue} 100% 60%)` }}
                    onClick={() => setAccentHue(preset.hue)}
                  />
                ))}

                <button
                  type="button"
                  role="radio"
                  aria-checked={isCustomAccent}
                  aria-label="Personalizado"
                  title="Personalizado"
                  data-active={isCustomAccent}
                  className="settings__swatch settings__swatch--custom"
                  onClick={() => setCustomOpen((v) => !v)}
                />
              </div>

              {(customOpen || isCustomAccent) && (
                <div className="settings__hue-slider">
                  <input
                    type="range"
                    min={0}
                    max={359}
                    value={accentHue}
                    onChange={(e) => setAccentHue(Number(e.target.value))}
                    aria-label="Matiz del color de acento"
                  />
                  <span className="settings__hue-value">{accentHue}°</span>
                </div>
              )}
            </div>
          </div>
        </section>

        <section className="settings__section">
          <h2>Rendimiento y Java (JVM / Runtime)</h2>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Perfil de rendimiento</span>
              <span className="settings__row-hint">
                {isCustomProfile
                  ? "Ajusta la RAM y la CPU manualmente abajo."
                  : "Elige Personalizado para ajustar la RAM y la CPU a mano."}
              </span>
            </div>
            <div
              className="settings__segmented"
              role="radiogroup"
              aria-label="Perfil de rendimiento"
            >
              {PERFORMANCE_PROFILES.map((profile) => (
                <button
                  key={profile.id}
                  type="button"
                  role="radio"
                  aria-checked={performanceProfile === profile.id}
                  data-active={performanceProfile === profile.id}
                  title={profile.description}
                  onClick={() => selectProfile(profile.id)}
                >
                  {profile.label}
                </button>
              ))}
            </div>
          </div>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">RAM máxima:</span>
              <span className="settings__row-hint">
                Memoria asignada tope para la JVM (-Xmx). {(ramMb / 1024).toFixed(1)} GB
                {systemInfo
                  ? ` de ${(systemInfo.totalMemoryMb / 1024).toFixed(1)} GB disponibles.`
                  : "."}
              </span>
            </div>
            <div className="settings__perf-slider">
              <input
                type="range"
                min={MIN_RAM_MB}
                max={maxRamMb}
                step={RAM_STEP_MB}
                value={ramMb}
                disabled={!isCustomProfile}
                onChange={(e) => handleRamChange(Number(e.target.value))}
                aria-label="RAM máxima"
              />
              <span className="settings__perf-value">{(ramMb / 1024).toFixed(1)} GB</span>
            </div>
          </div>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">RAM mínima inicial:</span>
              <span className="settings__row-hint">
                Memoria reservada por la JVM al iniciar Minecraft (-Xms).{" "}
                {(ramMinMb / 1024).toFixed(1)} GB.
              </span>
            </div>
            <div className="settings__perf-slider">
              <input
                type="range"
                min={512}
                max={ramMb}
                step={RAM_STEP_MB}
                value={ramMinMb}
                disabled={!isCustomProfile}
                onChange={(e) => handleRamMinChange(Number(e.target.value))}
                aria-label="RAM inicial mínima"
              />
              <span className="settings__perf-value">{(ramMinMb / 1024).toFixed(1)} GB</span>
            </div>
          </div>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">CPU:</span>
              <span className="settings__row-hint">
                Núcleos que puede usar la JVM (-XX:ActiveProcessorCount).
                {activeCores !== null ? ` ≈${activeCores} de ${systemInfo?.cpuCores} núcleos.` : ""}
              </span>
            </div>
            <div className="settings__perf-slider">
              <input
                type="range"
                min={MIN_CPU_PERCENT}
                max={100}
                step={5}
                value={cpuPercent}
                disabled={!isCustomProfile}
                onChange={(e) => handleCpuChange(Number(e.target.value))}
                aria-label="Porcentaje de CPU"
              />
              <span className="settings__perf-value">{cpuPercent}%</span>
            </div>
          </div>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Preset de optimización JVM</span>
              <span className="settings__row-hint">
                Configuraciones de Garbage Collector probadas para reducir tirones de FPS.
              </span>
            </div>
            <div
              className="settings__chips"
              role="radiogroup"
              aria-label="Preset de optimización JVM"
            >
              {JVM_PRESETS.map((preset) => (
                <button
                  key={preset.id}
                  type="button"
                  role="radio"
                  aria-checked={jvmPreset === preset.id}
                  data-active={jvmPreset === preset.id}
                  className="settings__chip"
                  title={preset.description}
                  onClick={() => handleJvmPresetChange(preset.id)}
                >
                  {preset.label}
                </button>
              ))}
            </div>
          </div>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Argumentos JVM personalizados</span>
              <span className="settings__row-hint">
                Parámetros adicionales que se pasarán a Java (separados por espacios).
              </span>
            </div>
            <div className="settings__input-wrap">
              <input
                type="text"
                className="settings__text-input"
                placeholder="-Dsun.java2d.opengl=true"
                value={customJvmArgs}
                onChange={(e) => handleCustomJvmArgsChange(e.target.value)}
              />
            </div>
          </div>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Ejecutable de Java</span>
              <span className="settings__row-hint">
                Gestionado automáticamente por Nightverix o ruta manual a javaw.exe.
              </span>
            </div>
            <div className="settings__segmented settings__segmented--wrap" role="radiogroup">
              <button
                type="button"
                role="radio"
                aria-checked={javaMode === "auto"}
                data-active={javaMode === "auto"}
                onClick={() => handleJavaModeChange("auto")}
              >
                Automático (Adoptium)
              </button>
              <button
                type="button"
                role="radio"
                aria-checked={javaMode === "custom"}
                data-active={javaMode === "custom"}
                onClick={() => handleJavaModeChange("custom")}
              >
                Personalizado
              </button>
            </div>
          </div>

          {javaMode === "custom" && (
            <div className="settings__row settings__row--sub">
              <div>
                <span className="settings__row-label">Ruta al binario de Java</span>
                <span className="settings__row-hint">Ruta absoluta a java / javaw.exe</span>
              </div>
              <div className="settings__file-picker">
                <input
                  type="text"
                  className="settings__text-input settings__text-input--path"
                  placeholder="C:\Program Files\Java\...\bin\javaw.exe"
                  value={customJavaPath}
                  onChange={(e) => {
                    setCustomJavaPath(e.target.value);
                    persistPerf({ customJavaPath: e.target.value });
                  }}
                />
                <button
                  type="button"
                  className="settings__btn-action"
                  onClick={browseJavaExecutable}
                >
                  Examinar…
                </button>
              </div>
            </div>
          )}
        </section>

        <section className="settings__section">
          <h2>Pantalla, Gráficos y Ventana del Juego</h2>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Resolución de la ventana</span>
              <span className="settings__row-hint">
                Resolución inicial con la que se abrirá la ventana de Minecraft.
              </span>
            </div>
            <div
              className="settings__chips"
              role="radiogroup"
              aria-label="Resolución de la ventana"
            >
              {RESOLUTION_PRESETS.map((p) => {
                const isActive =
                  p.width === 0 ? !currentPresetMatch : currentPresetMatch?.width === p.width;
                return (
                  <button
                    key={p.label}
                    type="button"
                    role="radio"
                    aria-checked={isActive}
                    data-active={isActive}
                    className="settings__chip"
                    onClick={() => {
                      if (p.width > 0) applyResolutionPreset(p.width, p.height);
                    }}
                  >
                    {p.label}
                  </button>
                );
              })}
            </div>
          </div>

          <div className="settings__row settings__row--sub">
            <div>
              <span className="settings__row-label">Dimensiones exactas (px)</span>
              <span className="settings__row-hint">Ancho × Alto de la ventana de juego.</span>
            </div>
            <div className="settings__res-inputs">
              <input
                type="number"
                min={640}
                max={7680}
                className="settings__text-input settings__text-input--num"
                value={windowWidth}
                onChange={(e) => {
                  const val = Number(e.target.value);
                  setWindowWidth(val);
                  persistAppSettings({
                    window: { width: val, height: windowHeight, fullscreen, launcherBehavior },
                  });
                }}
              />
              <span className="settings__res-separator">×</span>
              <input
                type="number"
                min={480}
                max={4320}
                className="settings__text-input settings__text-input--num"
                value={windowHeight}
                onChange={(e) => {
                  const val = Number(e.target.value);
                  setWindowHeight(val);
                  persistAppSettings({
                    window: { width: windowWidth, height: val, fullscreen, launcherBehavior },
                  });
                }}
              />
            </div>
          </div>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Pantalla completa (Fullscreen)</span>
              <span className="settings__row-hint">
                Inicia Minecraft automáticamente en pantalla completa (--fullscreen).
              </span>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={fullscreen}
              data-active={fullscreen}
              className="settings__switch"
              onClick={() => {
                const next = !fullscreen;
                setFullscreen(next);
                persistAppSettings({
                  window: {
                    width: windowWidth,
                    height: windowHeight,
                    fullscreen: next,
                    launcherBehavior,
                  },
                });
              }}
            >
              <span className="settings__switch-knob" />
            </button>
          </div>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Comportamiento del launcher al iniciar</span>
              <span className="settings__row-hint">
                Qué debe hacer la ventana de Nightverix cuando Minecraft se ejecute.
              </span>
            </div>
            <div className="settings__segmented" role="radiogroup">
              {LAUNCHER_BEHAVIOR_OPTIONS.map((opt) => (
                <button
                  key={opt.value}
                  type="button"
                  role="radio"
                  aria-checked={launcherBehavior === opt.value}
                  data-active={launcherBehavior === opt.value}
                  onClick={() => {
                    setLauncherBehavior(opt.value);
                    persistAppSettings({
                      window: {
                        width: windowWidth,
                        height: windowHeight,
                        fullscreen,
                        launcherBehavior: opt.value,
                      },
                    });
                  }}
                >
                  {opt.label}
                </button>
              ))}
            </div>
          </div>
        </section>

        <section className="settings__section">
          <h2>Cuentas, Skins y Seguridad</h2>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Modo Streamer / Privacidad</span>
              <span className="settings__row-hint">
                Oculta correos de cuenta, identificadores e IPs de servidores para proteger tu
                privacidad.
              </span>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={streamerMode}
              data-active={streamerMode}
              className="settings__switch"
              onClick={() => {
                const next = !streamerMode;
                setStreamerMode(next);
                persistAppSettings({ streamerMode: next });
              }}
            >
              <span className="settings__switch-knob" />
            </button>
          </div>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Recordar sesiones activas</span>
              <span className="settings__row-hint">
                Conserva los tokens de autenticación de forma segura para no iniciar sesión cada
                vez.
              </span>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={rememberSession}
              data-active={rememberSession}
              className="settings__switch"
              onClick={() => {
                const next = !rememberSession;
                if (
                  !next &&
                  !window.confirm(
                    "Se cerrarán las cuentas guardadas en este equipo y tendrás que iniciar sesión otra vez. ¿Continuar?",
                  )
                )
                  return;
                setRememberSession(next);
                persistAppSettings({ rememberSession: next });
              }}
            >
              <span className="settings__switch-knob" />
            </button>
          </div>
        </section>

        <section className="settings__section">
          <h2>Red, Descargas y Almacenamiento</h2>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Directorio de datos de Nightverix</span>
              <span className="settings__row-hint">
                Carpeta central donde se ubican instancias, configuraciones, skins y recursos.
              </span>
            </div>
            <div className="settings__path-display">
              <code className="settings__path-code" title={dataDirectory}>
                {dataDirectory || "Cargando…"}
              </code>
              <button
                type="button"
                className="settings__btn-action"
                onClick={() => openDataDirectory().catch(() => {})}
              >
                Abrir carpeta
              </button>
            </div>
          </div>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Hilos de descarga concurrentes</span>
              <span className="settings__row-hint">
                Cantidad de archivos descargados en paralelo durante la instalación (
                {concurrentDownloads} hilos).
              </span>
            </div>
            <div className="settings__perf-slider">
              <input
                type="range"
                min={2}
                max={16}
                step={1}
                value={concurrentDownloads}
                onChange={(e) => {
                  const val = Number(e.target.value);
                  setConcurrentDownloads(val);
                  persistAppSettings({ concurrentDownloads: val });
                }}
              />
              <span className="settings__perf-value">{concurrentDownloads}</span>
            </div>
          </div>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Mantenimiento de almacenamiento</span>
              <span className="settings__row-hint">
                Libera espacio en disco eliminando descargas temporales y registros antiguos.
              </span>
            </div>
            <div className="settings__actions-group">
              <button
                type="button"
                className="settings__btn-action"
                disabled={isCleaningCache}
                onClick={handleCleanCache}
              >
                {isCleaningCache ? "Limpiando…" : "Limpiar caché"}
              </button>
              <button
                type="button"
                className="settings__btn-action"
                disabled={isCleaningLogs}
                onClick={handleCleanLogs}
              >
                {isCleaningLogs ? "Limpiando…" : "Limpiar logs viejos"}
              </button>
            </div>
          </div>
          <StorageOverview
            usage={storageUsage}
            loading={storageUsageLoading}
            onRefresh={refreshStorageUsage}
            format={formatBytes}
          />
          {(cleanCacheStatus || cleanLogsStatus) && (
            <div className="settings__status-banner">
              {cleanCacheStatus && <span>{cleanCacheStatus}</span>}
              {cleanLogsStatus && <span>{cleanLogsStatus}</span>}
            </div>
          )}
        </section>

        <section className="settings__section">
          <h2>Integraciones y Funciones Sociales</h2>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Discord Rich Presence</span>
              <span className="settings__row-hint">
                Muestra en tu perfil de Discord que estás jugando con Nightverix Client.
              </span>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={discordEnabled}
              data-active={discordEnabled}
              className="settings__switch"
              onClick={toggleDiscordPresence}
            >
              <span className="settings__switch-knob" />
            </button>
          </div>

          {discordEnabled && (
            <>
              <div className="settings__row settings__row--sub">
                <div>
                  <span className="settings__row-label">Mostrar servidor en Discord</span>
                  <span className="settings__row-hint">
                    Muestra la dirección o IP del servidor multijugador en el estado de Discord.
                  </span>
                </div>
                <button
                  type="button"
                  role="switch"
                  aria-checked={discordShowServer}
                  data-active={discordShowServer}
                  className="settings__switch"
                  onClick={() => {
                    const next = !discordShowServer;
                    setDiscordShowServer(next);
                    persistAppSettings({ discordShowServer: next });
                  }}
                >
                  <span className="settings__switch-knob" />
                </button>
              </div>

              <div className="settings__row settings__row--sub">
                <div>
                  <span className="settings__row-label">Mostrar tiempo transcurrido</span>
                  <span className="settings__row-hint">
                    Muestra el contador de tiempo de juego en tu estado de Discord.
                  </span>
                </div>
                <button
                  type="button"
                  role="switch"
                  aria-checked={discordShowTime}
                  data-active={discordShowTime}
                  className="settings__switch"
                  onClick={() => {
                    const next = !discordShowTime;
                    setDiscordShowTime(next);
                    persistAppSettings({ discordShowTime: next });
                  }}
                >
                  <span className="settings__switch-knob" />
                </button>
              </div>
            </>
          )}

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Avisar al completar descargas</span>
              <span className="settings__row-hint">
                Notificación visual en el launcher cuando una instancia o modpack termine de
                instalarse.
              </span>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={notifyOnDownload}
              data-active={notifyOnDownload}
              className="settings__switch"
              onClick={() => {
                const next = !notifyOnDownload;
                setNotifyOnDownload(next);
                if (next) void requestDesktopNotificationPermission();
                persistAppSettings({ notifyOnDownload: next });
              }}
            >
              <span className="settings__switch-knob" />
            </button>
          </div>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Avisar cuando el juego esté listo</span>
              <span className="settings__row-hint">
                Notificación cuando la ventana de Minecraft haya terminado de cargar.
              </span>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={notifyOnGameReady}
              data-active={notifyOnGameReady}
              className="settings__switch"
              onClick={() => {
                const next = !notifyOnGameReady;
                setNotifyOnGameReady(next);
                if (next) void requestDesktopNotificationPermission();
                persistAppSettings({ notifyOnGameReady: next });
              }}
            >
              <span className="settings__switch-knob" />
            </button>
          </div>
        </section>

        <section className="settings__section">
          <h2>Consola, Registros y Depuración</h2>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Mostrar consola al iniciar</span>
              <span className="settings__row-hint">
                Abre el panel de salida de Java en la esquina cuando ejecutes una instancia.
              </span>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={showConsoleOnLaunch}
              data-active={showConsoleOnLaunch}
              className="settings__switch"
              onClick={() => setShowConsoleOnLaunch(!showConsoleOnLaunch)}
            >
              <span className="settings__switch-knob" />
            </button>
          </div>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">
                Auto-abrir consola en caso de fallo (Crash)
              </span>
              <span className="settings__row-hint">
                Abre automáticamente el visor de registros si Minecraft se cierra con un error.
              </span>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={autoOpenConsoleOnCrash}
              data-active={autoOpenConsoleOnCrash}
              className="settings__switch"
              onClick={() => {
                const next = !autoOpenConsoleOnCrash;
                setAutoOpenConsoleOnCrash(next);
                persistAppSettings({ autoOpenConsoleOnCrash: next });
              }}
            >
              <span className="settings__switch-knob" />
            </button>
          </div>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Nivel de detalle de registros</span>
              <span className="settings__row-hint">
                Filtro predeterminado para los mensajes y eventos de consola.
              </span>
            </div>
            <div className="settings__segmented" role="radiogroup">
              {LOG_LEVEL_OPTIONS.map((opt) => (
                <button
                  key={opt.value}
                  type="button"
                  role="radio"
                  aria-checked={logLevel === opt.value}
                  data-active={logLevel === opt.value}
                  onClick={() => {
                    setLogLevel(opt.value);
                    persistAppSettings({ logLevel: opt.value as "debug" | "info" | "warn" });
                  }}
                >
                  {opt.label}
                </button>
              ))}
            </div>
          </div>

          <div className="settings__row">
            <div>
              <span className="settings__row-label">Herramientas de diagnóstico</span>
              <span className="settings__row-hint">
                Inspecciona reportes de error o abre el inspector de desarrollo de Nightverix.
              </span>
            </div>
            <div className="settings__actions-group">
              <button
                type="button"
                className="settings__btn-action"
                onClick={handleInspectLatestCrash}
              >
                Ver último reporte de crash
              </button>
            </div>
          </div>
          {crashReportStatus && (
            <div className="settings__status-banner settings__status-banner--info">
              <span>{crashReportStatus}</span>
            </div>
          )}
        </section>

        <section className="settings__section">
          <h2>Privacidad</h2>
          <div className="settings__row">
            <div>
              <span className="settings__row-label">Sin telemetría</span>
              <span className="settings__row-hint">
                El launcher no recopila estadísticas de uso.
              </span>
            </div>
          </div>
        </section>

        <section className="settings__section">
          <h2>Acerca de</h2>
          <p className="settings__about">
            Nightverix Client {appVersion ? `v${appVersion}` : ""} — no es un producto oficial de
            Minecraft. No está aprobado por ni asociado con Mojang o Microsoft.
          </p>
        </section>
      </div>
    </PageScene>
  );
}
