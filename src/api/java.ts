import { invoke } from "@tauri-apps/api/core";

export interface JavaMissingInfo {
  major: number;
  message: string;
}

const JAVA_MISSING_RE = /^JAVA_MISSING:(\d+)::([\s\S]*)$/;

export function parseJavaMissing(raw: string): JavaMissingInfo | null {
  const match = raw.match(JAVA_MISSING_RE);
  return match ? { major: Number(match[1]), message: match[2] } : null;
}

export function stripJavaMissingMarker(raw: string): string {
  return raw.match(JAVA_MISSING_RE)?.[2] ?? raw;
}

export async function installJava(majorVersion: number): Promise<void> {
  return invoke<void>("install_java", { majorVersion });
}
