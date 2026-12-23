import { invoke } from "@tauri-apps/api/core";

export interface DeviceCodeInfo {
  deviceCode: string;
  userCode: string;
  verificationUri: string;
  verificationUriComplete: string | null;
  expiresIn: number;
  interval: number;
}

export interface PublicAccount {
  id: string;
  mcUuid: string;
  username: string;
}

export type LoginPollResult =
  | { status: "pending" }
  | { status: "success"; account: PublicAccount }
  | { status: "error"; message: string };

export async function startDeviceLogin(): Promise<DeviceCodeInfo> {
  return invoke<DeviceCodeInfo>("start_device_login");
}

export async function pollDeviceLogin(deviceCode: string): Promise<LoginPollResult> {
  return invoke<LoginPollResult>("poll_device_login", { deviceCode });
}

export async function listAccounts(): Promise<PublicAccount[]> {
  return invoke<PublicAccount[]>("list_accounts");
}

export async function getActiveAccount(): Promise<PublicAccount | null> {
  return invoke<PublicAccount | null>("get_active_account");
}

export async function setActiveAccount(id: string): Promise<void> {
  return invoke<void>("set_active_account", { id });
}

export async function removeAccount(id: string): Promise<void> {
  return invoke<void>("remove_account", { id });
}

export async function logoutAccount(): Promise<void> {
  return invoke<void>("logout_account");
}
