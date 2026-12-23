import { createContext, ReactNode, useContext, useEffect, useRef, useState } from "react";
import { createClient, Session } from "@supabase/supabase-js";
import { useRunningInstances } from "./RunningInstancesContext";

try {
  localStorage.removeItem("nightverix-social-session");
  localStorage.removeItem("nightverix-social-session-code-verifier");
  localStorage.removeItem("nightverix-social-session-user");
} catch {}

export const socialClient = createClient(
  import.meta.env.VITE_SUPABASE_URL || "https://example.supabase.co",
  import.meta.env.VITE_SUPABASE_PUBLISHABLE_KEY || "clave-publica",
  {
    auth: {
      storageKey: "nightverix-social-session",
      detectSessionInUrl: false,
      persistSession: false,
    },
  },
);

export interface SocialProfile {
  id: string;
  username: string;
}

export interface Friendship {
  id: string;
  sender: string;
  recipient: string;
  accepted: boolean;
}

export interface Invitation {
  id: string;
  sender: string;
  recipient: string;
  server_address: string;
  game_version: string;
  expires_at: string;
}

export interface BlockedUser {
  blocker: string;
  blocked: string;
}

interface Presence {
  id: string;
  status: string;
  game_version: string;
  seen_at: string;
}

type Mode = "online" | "away" | "offline";

interface SocialState {
  session: Session | null;
  loading: boolean;
  error: string;
  profile: SocialProfile | null;
  profiles: SocialProfile[];
  friends: Friendship[];
  invitations: Invitation[];
  presence: Presence[];
  blocks: BlockedUser[];
  mode: Mode;
  setMode: (mode: Mode) => void;
  refresh: () => Promise<void>;
}

const Context = createContext<SocialState | null>(null);

export function socialError(error: unknown): string {
  const e = error as { message?: string; code?: string };
  if (e?.code === "PGRST205" || e?.code === "PGRST202" || e?.code === "42P01")
    return "Falta activar la base de datos de Nightverix. Ejecuta supabase/nightverix-security.sql después de las migraciones social y chat en Supabase.";
  if (e?.code === "23505") return "Ese nombre ya está ocupado. Elige otro.";
  if (e?.message === "Invalid login credentials") return "Correo o contraseña incorrectos.";
  if (e?.message === "Email not confirmed") return "Confirma tu correo antes de iniciar sesión.";
  return e?.message || String(error);
}

export async function socialRpc(name: string, args: Record<string, unknown>) {
  const { error } = await socialClient.rpc(name, args);
  if (error) throw error;
}

export function SocialProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [profiles, setProfiles] = useState<SocialProfile[]>([]);
  const [friends, setFriends] = useState<Friendship[]>([]);
  const [invitations, setInvitations] = useState<Invitation[]>([]);
  const [presence, setPresence] = useState<Presence[]>([]);
  const [blocks, setBlocks] = useState<BlockedUser[]>([]);
  const [mode, updateMode] = useState<Mode>("offline");
  function setMode(next: Mode) {
    updateMode(next);
    try {
      if (userId) localStorage.setItem("nv-presence-mode:" + userId, next);
    } catch {}
  }
  const { running } = useRunningInstances();
  const userId = session?.user.id;
  const profile = profiles.find((p) => p.id === userId) ?? null;
  const [revision, setRevision] = useState(0);
  async function refresh() {
    setRevision((v) => v + 1);
  }

  useEffect(() => {
    const { data } = socialClient.auth.onAuthStateChange((_event, next) => {
      setSession(next);
      setLoading(false);
    });
    return () => data.subscription.unsubscribe();
  }, []);

  useEffect(() => {
    setBlocks([]);
    try {
      const saved = localStorage.getItem("nv-presence-mode:" + userId);
      updateMode(saved === "online" || saved === "away" ? saved : "offline");
    } catch {
      updateMode("offline");
    }
    setProfiles([]);
    setFriends([]);
    setInvitations([]);
    setPresence([]);
    setError("");
  }, [userId]);

  useEffect(() => {
    if (!userId) return;
    let active = true;
    let fetching = false;
    async function read() {
      if (fetching) return;
      fetching = true;
      try {
        const [f, i, p, b] = await Promise.all([
          socialClient
            .from("nv_friendships")
            .select("*")
            .or(`sender.eq.${userId},recipient.eq.${userId}`),
          socialClient
            .from("nv_invitations")
            .select("*")
            .eq("recipient", userId!)
            .gt("expires_at", new Date().toISOString()),
          socialClient.from("nv_presence").select("*"),
          socialClient.from("nv_blocks").select("blocker,blocked").eq("blocker", userId!),
        ]);
        if (f.error || i.error || p.error || b.error)
          throw f.error || i.error || p.error || b.error;
        const ids = new Set<string>([userId!]);
        (f.data as Friendship[]).forEach((row) => {
          ids.add(row.sender);
          ids.add(row.recipient);
        });
        (i.data as Invitation[]).forEach((row) => ids.add(row.sender));
        (b.data as BlockedUser[]).forEach((row) => ids.add(row.blocked));
        const names = await socialClient
          .from("nv_profiles")
          .select("id,username")
          .in("id", [...ids]);
        if (names.error) throw names.error;
        if (active) {
          setBlocks(b.data);
          setProfiles(names.data);
          setFriends(f.data);
          setInvitations(i.data);
          setPresence(p.data);
          setError("");
        }
      } catch (e) {
        if (active) setError(socialError(e));
      } finally {
        fetching = false;
      }
    }
    void read();
    const timer = window.setInterval(() => void read(), 10_000);
    return () => {
      active = false;
      clearInterval(timer);
    };
  }, [userId, revision]);

  const heartbeatQueue = useRef<Promise<void>>(Promise.resolve());
  const version = running[0]?.versionId ?? "";
  useEffect(() => {
    if (!userId || !profile) return;
    const status = mode === "online" && version ? "playing" : mode;
    let active = true;
    const beat = () => {
      heartbeatQueue.current = heartbeatQueue.current
        .then(async () => {
          if (active)
            await socialRpc("nv_heartbeat", {
              p_status: status,
              p_version: status === "playing" ? version : "",
            });
        })
        .catch((e) => {
          if (active) setError(socialError(e));
        });
      return heartbeatQueue.current;
    };
    void beat();
    if (status === "offline")
      return () => {
        active = false;
      };
    const timer = window.setInterval(() => void beat(), 60_000);
    return () => {
      active = false;
      clearInterval(timer);
    };
  }, [userId, profile?.id, mode, version]);

  return (
    <Context.Provider
      value={{
        session,
        loading,
        error,
        profile,
        profiles,
        friends,
        invitations,
        presence,
        blocks,
        mode,
        setMode,
        refresh,
      }}
    >
      {children}
    </Context.Provider>
  );
}

export function useSocial() {
  const value = useContext(Context);
  if (!value) throw new Error("SocialProvider no disponible");
  return value;
}
