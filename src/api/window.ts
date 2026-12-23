import { invoke } from "@tauri-apps/api/core";
import { getCurrentWindow } from "@tauri-apps/api/window";
import { openUrl } from "@tauri-apps/plugin-opener";
import { listen } from "@tauri-apps/api/event";

export const windowControls = {
  minimize: () => getCurrentWindow().minimize(),
  hide: () => getCurrentWindow().hide(),
  toggleMaximize: () => getCurrentWindow().toggleMaximize(),
  close: () => getCurrentWindow().close(),
  startDragging: () => getCurrentWindow().startDragging(),
};

export async function quitApplication(): Promise<void> {
  return invoke<void>("quit_application");
}

export function onTrayNavigate(callback: (route: string) => void) {
  return listen<string>("tray-navigate", (event) => callback(event.payload));
}

export async function openInBrowser(url: string): Promise<void> {
  await openUrl(url);
}
