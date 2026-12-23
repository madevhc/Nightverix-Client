import { invoke } from "@tauri-apps/api/core";

export async function getDiscordPresenceEnabled(): Promise<boolean> {
  return invoke<boolean>("get_discord_presence_enabled");
}

export async function setDiscordPresenceEnabled(enabled: boolean): Promise<void> {
  return invoke<void>("set_discord_presence_enabled", { enabled });
}
