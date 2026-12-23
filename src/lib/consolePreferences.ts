export const CONSOLE_ON_LAUNCH_STORAGE_KEY = "nightverix:console-on-launch";

export function readConsoleOnLaunchPreference(): boolean {
  if (typeof window === "undefined") return true;
  return window.localStorage.getItem(CONSOLE_ON_LAUNCH_STORAGE_KEY) !== "false";
}

export function saveConsoleOnLaunchPreference(enabled: boolean): void {
  window.localStorage.setItem(CONSOLE_ON_LAUNCH_STORAGE_KEY, String(enabled));
}
