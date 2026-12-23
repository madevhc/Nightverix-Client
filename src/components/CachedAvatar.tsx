import { useEffect, useState } from "react";

const AVATAR_CACHE_TTL_MS = 6 * 60 * 60 * 1000;
const AVATAR_CACHE_PREFIX = "nightverix:avatar:v1:";
const avatarMemory = new Map<string, { savedAt: number; dataUrl: string }>();
const avatarPending = new Map<string, Promise<string>>();

function remoteAvatarUrl(username: string) {
  return `https://mc-heads.net/avatar/${encodeURIComponent(username)}/64`;
}

function readAvatar(username: string) {
  const memory = avatarMemory.get(username);
  if (memory && Date.now() - memory.savedAt < AVATAR_CACHE_TTL_MS) return memory.dataUrl;
  try {
    const raw = localStorage.getItem(`${AVATAR_CACHE_PREFIX}${username}`);
    if (!raw) return null;
    const cached = JSON.parse(raw) as { savedAt: number; dataUrl: string };
    if (!cached?.dataUrl || Date.now() - cached.savedAt >= AVATAR_CACHE_TTL_MS) return null;
    avatarMemory.set(username, cached);
    return cached.dataUrl;
  } catch {
    return null;
  }
}

function blobToDataUrl(blob: Blob) {
  return new Promise<string>((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () =>
      typeof reader.result === "string"
        ? resolve(reader.result)
        : reject(new Error("Avatar inválido"));
    reader.onerror = () => reject(reader.error ?? new Error("No se pudo leer el avatar"));
    reader.readAsDataURL(blob);
  });
}

async function fetchAvatar(username: string) {
  const cached = readAvatar(username);
  if (cached) return cached;
  const pending = avatarPending.get(username);
  if (pending) return pending;

  const request = fetch(remoteAvatarUrl(username))
    .then(async (response) => {
      if (!response.ok) throw new Error(`Avatar HTTP ${response.status}`);
      const blob = await response.blob();
      if (blob.size > 96 * 1024) throw new Error("Avatar demasiado grande");
      const dataUrl = await blobToDataUrl(blob);
      const value = { savedAt: Date.now(), dataUrl };
      avatarMemory.set(username, value);
      try {
        localStorage.setItem(`${AVATAR_CACHE_PREFIX}${username}`, JSON.stringify(value));
      } catch {}
      return dataUrl;
    })
    .catch(() => remoteAvatarUrl(username))
    .finally(() => avatarPending.delete(username));
  avatarPending.set(username, request);
  return request;
}

export function CachedAvatar({
  username,
  className,
  alt = "",
  loading,
}: {
  username: string;
  className?: string;
  alt?: string;
  loading?: "eager" | "lazy";
}) {
  const [src, setSrc] = useState(() => readAvatar(username));

  useEffect(() => {
    let cancelled = false;
    setSrc(readAvatar(username));
    void fetchAvatar(username).then((next) => {
      if (!cancelled) setSrc(next);
    });
    return () => {
      cancelled = true;
    };
  }, [username]);

  return src ? (
    <img src={src} className={className} alt={alt} loading={loading} />
  ) : (
    <span className={className} aria-hidden="true" />
  );
}
