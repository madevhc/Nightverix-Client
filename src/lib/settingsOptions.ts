import { type ThemeMode } from "../styles/tokens";

export const THEME_OPTIONS: { value: ThemeMode; label: string }[] = [
  { value: "light", label: "Claro" },
  { value: "dark", label: "Oscuro" },
  { value: "system", label: "Sistema" },
];

export const PERFORMANCE_PROFILES = [
  {
    id: "laptop",
    label: "Portátil",
    description: "Prioriza autonomía y temperatura.",
    ramRatio: 0.3,
    cpuPercent: 50,
  },
  {
    id: "gaming",
    label: "Gaming",
    description: "Equilibrio entre FPS y estabilidad.",
    ramRatio: 0.5,
    cpuPercent: 75,
  },
  {
    id: "workstation",
    label: "Workstation",
    description: "Máximo rendimiento disponible.",
    ramRatio: 0.75,
    cpuPercent: 100,
  },
  {
    id: "custom",
    label: "Personalizado",
    description: "Ajusta RAM y CPU a mano.",
    ramRatio: null,
    cpuPercent: null,
  },
] as const;

export type ProfileId = (typeof PERFORMANCE_PROFILES)[number]["id"];

export const RESOLUTION_PRESETS = [
  { label: "854 × 480", width: 854, height: 480 },
  { label: "1024 × 768", width: 1024, height: 768 },
  { label: "1280 × 720 (720p)", width: 1280, height: 720 },
  { label: "1920 × 1080 (1080p)", width: 1920, height: 1080 },
  { label: "Personalizada", width: 0, height: 0 },
];

export const JVM_PRESETS = [
  { id: "none", label: "Estándar", description: "Banderas por defecto de Minecraft." },
  {
    id: "aikar",
    label: "Aikar's Flags (Optimizado)",
    description: "Flags optimizados de la comunidad con G1GC para evitar tirones de lag.",
  },
  {
    id: "g1gc",
    label: "G1GC Rendimiento",
    description: "Recolector G1GC con pre-reserva de memoria (-XX:+AlwaysPreTouch).",
  },
  {
    id: "shenandoah",
    label: "Shenandoah GC",
    description: "Recolector de pausa ultracorta diseñado para baja latencia.",
  },
  {
    id: "zgc",
    label: "Generational ZGC",
    description: "Recolector de latencia ultrabaja escalable.",
  },
];

export const LAUNCHER_BEHAVIOR_OPTIONS = [
  { value: "keep_open", label: "Mantener abierto" },
  { value: "minimize", label: "Minimizar" },
  { value: "background", label: "Segundo plano" },
  { value: "close", label: "Cerrar launcher" },
] as const;

export const LOG_LEVEL_OPTIONS = [
  { value: "debug", label: "Debug (Todo)" },
  { value: "info", label: "Info (Estándar)" },
  { value: "warn", label: "Solo advertencias/errores" },
];

export const MIN_RAM_MB = 1024;
export const RAM_STEP_MB = 256;
export const MIN_CPU_PERCENT = 10;

export function ramForProfile(id: ProfileId, totalMemoryMb: number): number {
  const profile = PERFORMANCE_PROFILES.find((p) => p.id === id);
  if (!profile || profile.ramRatio === null) return MIN_RAM_MB;
  const raw = Math.round((totalMemoryMb * profile.ramRatio) / RAM_STEP_MB) * RAM_STEP_MB;
  return Math.min(Math.max(raw, MIN_RAM_MB), totalMemoryMb || raw);
}

export function cpuForProfile(id: ProfileId): number {
  const profile = PERFORMANCE_PROFILES.find((p) => p.id === id);
  return profile?.cpuPercent ?? MIN_CPU_PERCENT;
}
