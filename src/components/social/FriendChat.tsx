import { FormEvent, useEffect, useRef, useState } from "react";
import { socialClient, socialError } from "../../context/SocialContext";
import "./FriendChat.css";

interface Message {
  id: string;
  sender: string;
  body: string;
  created_at: string;
}

export function FriendChat({
  userId,
  friendId,
  friendshipId,
  name,
  onClose,
}: {
  userId: string;
  friendId: string;
  friendshipId: string;
  name: string;
  onClose: () => void;
}) {
  const [messages, setMessages] = useState<Message[]>([]);
  const [draft, setDraft] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [sending, setSending] = useState(false);
  const [older, setOlder] = useState(false);
  const [hasOlder, setHasOlder] = useState(false);
  const [connected, setConnected] = useState(false);
  const list = useRef<HTMLDivElement>(null);
  const input = useRef<HTMLTextAreaElement>(null);
  const alive = useRef(true);
  const pending = useRef<{ body: string; id: string } | null>(null);
  const sendLock = useRef(false);
  const readRef = useRef<() => Promise<void>>(async () => {});
  useEffect(() => {
    alive.current = true;
    let active = true;
    let reading = false;
    let firstRead = true;
    const read = async () => {
      if (reading) return;
      reading = true;
      try {
        const { data, error: e } = await socialClient
          .from("nv_messages")
          .select("id,sender,body,created_at")
          .eq("friendship_id", friendshipId)
          .order("created_at", { ascending: false })
          .order("id", { ascending: false })
          .limit(100);
        if (e) throw e;
        if (!active) return;
        const rows = (data ?? []) as Message[];
        setMessages((previous) => {
          const merged = new Map(previous.map((m) => [m.id, m]));
          rows.forEach((m) => merged.set(m.id, m));
          return [...merged.values()].sort(
            (a, b) => a.created_at.localeCompare(b.created_at) || a.id.localeCompare(b.id),
          );
        });
        if (firstRead) {
          setHasOlder(rows.length === 100);
          firstRead = false;
        }
        setError("");
        setConnected(true);
      } catch (e) {
        if (active) {
          setConnected(false);
          setError(chatError(e));
        }
      } finally {
        reading = false;
        if (active) setLoading(false);
      }
    };
    readRef.current = read;
    void read();
    input.current?.focus();
    const timer = window.setInterval(() => void read(), 5000);
    return () => {
      active = false;
      alive.current = false;
      clearInterval(timer);
    };
  }, [userId, friendshipId]);
  const newest = messages[messages.length - 1]?.id;
  useEffect(() => {
    const el = list.current;
    if (el) el.scrollTop = el.scrollHeight;
  }, [newest]);
  async function loadOlder() {
    if (older || !messages.length) return;
    setOlder(true);
    setError("");
    const first = messages[0];
    const before = list.current?.scrollHeight ?? 0;
    try {
      const { data, error: e } = await socialClient
        .from("nv_messages")
        .select("id,sender,body,created_at")
        .eq("friendship_id", friendshipId)
        .or(
          `created_at.lt.${first.created_at},and(created_at.eq.${first.created_at},id.lt.${first.id})`,
        )
        .order("created_at", { ascending: false })
        .order("id", { ascending: false })
        .limit(100);
      if (e) throw e;
      if (!alive.current) return;
      const rows = (data ?? []) as Message[];
      setMessages((previous) => {
        const merged = new Map(previous.map((m) => [m.id, m]));
        rows.forEach((m) => merged.set(m.id, m));
        return [...merged.values()].sort(
          (a, b) => a.created_at.localeCompare(b.created_at) || a.id.localeCompare(b.id),
        );
      });
      setHasOlder(rows.length === 100);
      requestAnimationFrame(() => {
        if (list.current) list.current.scrollTop += list.current.scrollHeight - before;
      });
    } catch (e) {
      if (alive.current) setError(chatError(e));
    } finally {
      if (alive.current) setOlder(false);
    }
  }
  async function send(e: FormEvent) {
    e.preventDefault();
    const body = draft.trim();
    if (sendLock.current || !body) return;
    sendLock.current = true;
    setSending(true);
    setError("");
    if (pending.current?.body !== body) pending.current = { body, id: crypto.randomUUID() };
    try {
      const { error: e } = await socialClient.rpc("nv_send_message", {
        p_recipient: friendId,
        p_body: body,
        p_client_id: pending.current.id,
      });
      if (e) throw e;
      if (!alive.current) return;
      pending.current = null;
      setDraft("");
      await readRef.current();
    } catch (e) {
      if (alive.current) setError(chatError(e));
    } finally {
      sendLock.current = false;
      if (alive.current) {
        setSending(false);
        input.current?.focus();
      }
    }
  }
  return (
    <section className="friend-chat glass-card" aria-label={`Chat con ${name}`}>
      <header>
        <div className="friend-avatar">{name.slice(0, 2).toUpperCase()}</div>
        <div>
          <span className="friends-eyebrow">MENSAJES DIRECTOS</span>
          <h2>{name}</h2>
          <small>
            {connected
              ? "Chat conectado · actualización cada 5 s"
              : "Reconectando · comprobación automática cada 5 s"}
          </small>
        </div>
        <button onClick={onClose} aria-label="Cerrar chat">
          ×
        </button>
      </header>
      <div
        className="friend-chat__messages"
        ref={list}
        role="log"
        aria-label="Mensajes"
        aria-live="polite"
      >
        {hasOlder && (
          <button disabled={older} onClick={() => void loadOlder()}>
            {older ? "Cargando…" : "Ver mensajes anteriores"}
          </button>
        )}
        {loading ? (
          <p className="friend-chat__empty">Cargando conversación…</p>
        ) : (
          !messages.length && (
            <p className="friend-chat__empty">
              Saluda a {name}. Aquí empieza vuestra conversación.
            </p>
          )
        )}
        {messages.map((m) => (
          <article
            key={m.id}
            className={`friend-chat__bubble${m.sender === userId ? " friend-chat__bubble--mine" : ""}`}
          >
            <span>{m.body}</span>
            <time dateTime={m.created_at}>
              {m.sender === userId ? "Tú · " : ""}
              {new Date(m.created_at).toLocaleString("es-ES", {
                day: "2-digit",
                month: "2-digit",
                hour: "2-digit",
                minute: "2-digit",
              })}
            </time>
          </article>
        ))}
      </div>
      {error && (
        <p className="friends-notice friends-notice--error" role="alert">
          {error}
        </p>
      )}
      <form onSubmit={send}>
        <label htmlFor="chat-message">Mensaje para {name}</label>
        <textarea
          id="chat-message"
          ref={input}
          value={draft}
          disabled={sending}
          maxLength={1000}
          placeholder="Escribe un mensaje…"
          onChange={(e) => setDraft(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter" && !e.shiftKey && !e.nativeEvent.isComposing) {
              e.preventDefault();
              e.currentTarget.form?.requestSubmit();
            }
          }}
        />
        <div>
          <small>
            Solo texto · filtro de palabras · {draft.length}/1000
            <br />
            Enter para enviar · Mayús + Enter para otra línea
          </small>
          <button className="friends-primary" disabled={sending || loading || !draft.trim()}>
            {sending ? "Enviando…" : "Enviar mensaje"}
          </button>
        </div>
      </form>
    </section>
  );
}

function chatError(e: unknown) {
  const code = (e as { code?: string })?.code;
  if (["PGRST205", "PGRST202", "42P01"].includes(code ?? ""))
    return "El chat aún no está activado. Ejecuta las migraciones social, chat y nightverix-security.sql en Supabase.";
  return socialError(e);
}
