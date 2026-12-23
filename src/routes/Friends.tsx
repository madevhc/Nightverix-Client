import { FormEvent, useRef, useState } from "react";
import { writeText } from "@tauri-apps/plugin-clipboard-manager";
import { PageScene, PageHeader } from "../components/PageScene";
import { socialClient, socialError, socialRpc, useSocial } from "../context/SocialContext";
import "./Friends.css";
import { AccountSecurity, AccountIcon } from "../components/social/AccountSecurity";
import { FriendChat } from "../components/social/FriendChat";
import { AccountsClosedNotice } from "../components/social/AccountsClosedNotice";
import { SOCIAL_ACCOUNTS_OPEN } from "../lib/features";
import { FriendActionIcon } from "../components/social/FriendIcons";
import { PaperPlaneGraphic } from "../components/social/PaperPlaneGraphic";

interface FlyingPlane {
  id: number;
  startX: number;
  startY: number;
  targetX: number;
  targetY: number;
}

export default function Friends() {
  const social = useSocial();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [register, setRegister] = useState(false);
  const [recover, setRecover] = useState(false);
  const [settingsFor, setSettingsFor] = useState<string | null>(null);
  const [username, setUsername] = useState("");
  const [search, setSearch] = useState("");
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const [chatTo, setChatTo] = useState<string | null>(null);
  const [inviteTo, setInviteTo] = useState<string | null>(null);
  const [address, setAddress] = useState("");
  const [version, setVersion] = useState("");
  const [flyingPlanes, setFlyingPlanes] = useState<FlyingPlane[]>([]);
  const sendBtnRef = useRef<HTMLButtonElement>(null);

  function launchPaperPlane() {
    const rect = sendBtnRef.current?.getBoundingClientRect();
    const startX = rect ? rect.left + rect.width / 2 : window.innerWidth * 0.75;
    const startY = rect ? rect.top + rect.height / 2 : 140;
    const targetX = Math.max(window.innerWidth - startX + 320, 550);
    const targetY = -(startY + 300);

    const id = Date.now() + Math.random();
    setFlyingPlanes((prev) => [...prev, { id, startX, startY, targetX, targetY }]);

    window.setTimeout(() => {
      setFlyingPlanes((prev) => prev.filter((p) => p.id !== id));
    }, 1600);
  }
  const uid = social.session?.user.id;
  const name = (id: string) => social.profiles.find((p) => p.id === id)?.username ?? "Usuario";
  async function action(fn: () => Promise<void>, success = "") {
    if (busy) return;
    setBusy(true);
    setError("");
    setMessage("");
    try {
      await fn();
      await social.refresh();
      if (success) setMessage(success);
    } catch (e) {
      setError(socialError(e));
    } finally {
      setBusy(false);
    }
  }
  function login(e: FormEvent) {
    e.preventDefault();
    void action(async () => {
      if (recover) {
        const result = await socialClient.auth.resetPasswordForEmail(email.trim(), {
          redirectTo: "https://nightverixclient.netlify.app/recuperar-cuenta.html",
        });
        if (result.error) throw result.error;
        setPassword("");
        setMessage(
          "Si existe una cuenta con ese correo, recibirás un enlace para recuperar la contraseña. Revisa también Spam.",
        );
        return;
      }
      const result = register
        ? await socialClient.auth.signUp({
            email: email.trim(),
            password,
            options: {
              emailRedirectTo: "https://nightverixclient.netlify.app/cuenta-confirmada.html",
            },
          })
        : await socialClient.auth.signInWithPassword({ email: email.trim(), password });
      if (result.error) throw result.error;
      setPassword("");
      if (register && !result.data.session)
        setMessage(
          "Revisa tu correo, confirma la cuenta y vuelve aquí para iniciar sesión. Si no encuentras el mensaje en la bandeja de entrada, revisa la carpeta de Spam o correo no deseado.",
        );
    });
  }
  function block(id: string) {
    if (
      window.confirm(
        "¿Bloquear a este usuario? Se eliminarán la amistad y la conversación. No podrá enviarte solicitudes, mensajes ni invitaciones mientras siga bloqueado.",
      )
    )
      void action(
        () => socialRpc("nv_block_user", { p_user: id, p_block: true }),
        "Usuario bloqueado.",
      );
  }
  const accepted = social.friends.filter((f) => f.accepted);
  const pending = social.friends.filter((f) => !f.accepted);
  return (
    <PageScene className="friends-page">
      <PageHeader
        eyebrow="COMUNIDAD"
        title="Juega en compañía"
        subtitle="Tus amigos, vuestra próxima partida."
        actions={
          social.session && (
            <button
              disabled={busy}
              onClick={() =>
                void action(async () => {
                  if (social.profile)
                    await socialRpc("nv_heartbeat", { p_status: "offline", p_version: "" }).catch(
                      () => {},
                    );
                  const result = await socialClient.auth.signOut({ scope: "local" });
                  if (result.error) throw result.error;
                })
              }
            >
              Cerrar sesión social
            </button>
          )
        }
      />
      {(error || social.error) && (
        <div className="friends-notice friends-notice--error" role="alert">
          {error || social.error}
        </div>
      )}
      {message && (
        <div className="friends-notice" role="status">
          {message}
        </div>
      )}
      {social.loading ? (
        <p>Cargando tu cuenta…</p>
      ) : !SOCIAL_ACCOUNTS_OPEN ? (
        <AccountsClosedNotice />
      ) : !social.session ? (
        <section className="friends-auth glass-card">
          <div>
            <span className="friends-eyebrow">CUENTA NIGHTVERIX</span>
            <h2>Un lugar para tus amigos.</h2>
            <p>
              Crea tu identidad social y encuentra a tus compañeros, uses una cuenta Microsoft o un
              perfil local.
            </p>
            <p>Esta cuenta gestiona los amigos; tu sesión de Minecraft se administra en Cuenta.</p>
          </div>
          <form onSubmit={login}>
            <h3>
              {recover ? "Recuperar contraseña" : register ? "Crear cuenta" : "Entrar a Nightverix"}
            </h3>
            <label>
              Correo electrónico
              <input
                type="email"
                required
                autoComplete="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
              />
            </label>
            {!recover && (
              <label>
                Contraseña
                <input
                  type="password"
                  required
                  minLength={8}
                  autoComplete={register ? "new-password" : "current-password"}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                />
              </label>
            )}
            <button className="friends-primary" disabled={busy}>
              {busy
                ? "Conectando…"
                : recover
                  ? "Enviar enlace de recuperación"
                  : register
                    ? "Crear cuenta"
                    : "Iniciar sesión"}
            </button>
            <button
              type="button"
              disabled={busy}
              onClick={() => {
                setRegister(recover ? false : !register);
                setRecover(false);
                setPassword("");
                setMessage("");
              }}
            >
              {recover
                ? "Volver a iniciar sesión"
                : register
                  ? "Ya tengo una cuenta"
                  : "Crear una cuenta nueva"}
            </button>
            <button
              type="button"
              disabled={busy}
              onClick={() => {
                setRecover(true);
                setRegister(false);
                setPassword("");
                setError("");
                setMessage("");
              }}
            >
              He olvidado mi contraseña
            </button>
          </form>
        </section>
      ) : !social.profile ? (
        <form
          className="glass-card friends-setup"
          onSubmit={(e) => {
            e.preventDefault();
            void action(() => socialRpc("nv_set_username", { p_username: username }));
          }}
        >
          <button
            type="button"
            className="account-settings-trigger"
            onClick={() => setSettingsFor(uid ?? null)}
            aria-haspopup="dialog"
          >
            <AccountIcon type="settings" />
            Ajustes de cuenta
          </button>
          <h2>¿Cómo te encontrarán tus amigos?</h2>
          <p>Elige un nombre social único. No cambia tu nombre de Minecraft.</p>
          <label>
            Nombre Nightverix
            <input
              required
              pattern="[A-Za-z0-9_]{3,24}"
              minLength={3}
              maxLength={24}
              value={username}
              onChange={(e) => setUsername(e.target.value)}
            />
          </label>
          <small>Entre 3 y 24 letras, números o guiones bajos.</small>
          <button className="friends-primary" disabled={busy}>
            Guardar nombre
          </button>
        </form>
      ) : (
        <>
          <section className="friends-toolbar glass-card">
            <div>
              <span className="friends-eyebrow">TU IDENTIDAD</span>
              <h2>{social.profile.username}</h2>
            </div>
            <label>
              Tu estado
              <select
                value={social.mode}
                onChange={(e) => social.setMode(e.target.value as typeof social.mode)}
              >
                <option value="online">En línea · automático al jugar</option>
                <option value="away">Ausente</option>
                <option value="offline">Invisible</option>
              </select>
            </label>
            <button
              className="account-settings-trigger"
              aria-haspopup="dialog"
              onClick={() => setSettingsFor(uid ?? null)}
            >
              <AccountIcon type="settings" />
              Ajustes de cuenta
            </button>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                const targetUser = search.trim();
                if (!targetUser) return;
                void action(async () => {
                  await socialRpc("nv_request_friend", { p_username: targetUser });
                  setSearch("");
                  launchPaperPlane();
                }, "Solicitud procesada. Si el contacto está disponible, aparecerá en Solicitudes.");
              }}
            >
              <label>
                Añadir amigo
                <input
                  placeholder="Nombre exacto de Nightverix"
                  required
                  maxLength={24}
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                />
              </label>
              <button ref={sendBtnRef} type="submit" disabled={busy} className="friends-send-btn">
                <FriendActionIcon type="plane" />
                <span>Enviar solicitud</span>
              </button>
            </form>
          </section>
          <div className="friends-columns">
            <section className="glass-card friends-list">
              <h2>
                Mis amigos <span>{accepted.length}</span>
              </h2>
              {!accepted.length && (
                <div className="friends-empty">
                  <h3>Las buenas partidas empiezan aquí.</h3>
                  <p>Comparte tu nombre y envía tu primera solicitud.</p>
                </div>
              )}
              {accepted.map((f) => {
                const id = f.sender === uid ? f.recipient : f.sender;
                const presence = social.presence.find((p) => p.id === id);
                const state =
                  presence && Date.now() - Date.parse(presence.seen_at) < 150_000
                    ? presence.status
                    : "offline";
                const label =
                  state === "playing"
                    ? `Jugando · ${presence?.game_version}`
                    : state === "online"
                      ? "En línea"
                      : state === "away"
                        ? "Ausente"
                        : "Desconectado";
                return (
                  <article className="friend-row" key={f.id}>
                    <div className="friend-avatar">{name(id).slice(0, 2).toUpperCase()}</div>
                    <div className="friend-identity">
                      <strong>{name(id)}</strong>
                      <small data-status={state}>{label}</small>
                    </div>
                    <div className="friend-row__actions">
                      <button
                        type="button"
                        className="friend-action-btn friend-action-btn--chat"
                        aria-label={`Abrir chat con ${name(id)}`}
                        title={`Abrir chat con ${name(id)}`}
                        onClick={() => setChatTo(id)}
                      >
                        <FriendActionIcon type="chat" />
                      </button>
                      <button
                        type="button"
                        className="friend-action-btn friend-action-btn--invite"
                        disabled={busy}
                        aria-label={`Invitar a ${name(id)} a jugar`}
                        title={`Invitar a ${name(id)} a jugar`}
                        onClick={() => setInviteTo(id)}
                      >
                        <FriendActionIcon type="invite" />
                      </button>
                      <button
                        type="button"
                        className="friend-action-btn friend-action-btn--block"
                        disabled={busy}
                        aria-label={`Bloquear a ${name(id)}`}
                        title={`Bloquear a ${name(id)}`}
                        onClick={() => block(id)}
                      >
                        <FriendActionIcon type="block" />
                      </button>
                      <button
                        type="button"
                        className="friend-action-btn friend-action-btn--remove"
                        disabled={busy}
                        aria-label={`Eliminar a ${name(id)} de amigos`}
                        title={`Eliminar a ${name(id)} de amigos`}
                        onClick={() => {
                          if (
                            window.confirm(
                              `¿Eliminar a ${name(id)} de tus amigos? También se borrará vuestra conversación.`,
                            )
                          ) {
                            void action(() =>
                              socialRpc("nv_friend_action", { p_id: f.id, p_action: "remove" }),
                            );
                          }
                        }}
                      >
                        <FriendActionIcon type="remove" />
                      </button>
                    </div>
                  </article>
                );
              })}
            </section>
            <aside className="friends-aside">
              <section className="glass-card friends-list">
                <h2>
                  Solicitudes <span>{pending.length}</span>
                </h2>
                {!pending.length && <p className="friends-muted">Estás al día.</p>}
                {pending.map((f) => (
                  <article className="friend-request" key={f.id}>
                    <strong>{name(f.sender === uid ? f.recipient : f.sender)}</strong>
                    <small>{f.sender === uid ? "Solicitud enviada" : "Quiere ser tu amigo"}</small>
                    <div>
                      {f.recipient === uid && (
                        <button disabled={busy} onClick={() => block(f.sender)}>
                          Bloquear
                        </button>
                      )}
                      {f.recipient === uid && (
                        <button
                          disabled={busy}
                          className="friends-primary"
                          onClick={() =>
                            void action(() =>
                              socialRpc("nv_friend_action", { p_id: f.id, p_action: "accept" }),
                            )
                          }
                        >
                          Aceptar
                        </button>
                      )}
                      <button
                        disabled={busy}
                        onClick={() =>
                          void action(() =>
                            socialRpc("nv_friend_action", { p_id: f.id, p_action: "remove" }),
                          )
                        }
                      >
                        {f.sender === uid ? "Cancelar" : "Rechazar"}
                      </button>
                    </div>
                  </article>
                ))}
              </section>
              <section className="glass-card friends-list">
                <h2>Invitaciones</h2>
                {!social.invitations.length && (
                  <p className="friends-muted">Aquí aparecerá vuestra próxima partida.</p>
                )}
                {social.invitations.map((i) => (
                  <article className="friend-request" key={i.id}>
                    <strong>{name(i.sender)} te invita a jugar</strong>
                    <small>Minecraft {i.game_version} · caduca en 15 minutos desde el envío</small>
                    <code>{i.server_address}</code>
                    <div>
                      <button
                        disabled={busy}
                        onClick={() =>
                          void action(
                            () => writeText(i.server_address),
                            "Dirección copiada. En Minecraft, abre Multijugador → Conexión directa y pégala.",
                          )
                        }
                      >
                        Copiar dirección
                      </button>
                      <button
                        disabled={busy}
                        onClick={() =>
                          void action(() => socialRpc("nv_dismiss_invite", { p_id: i.id }))
                        }
                      >
                        Descartar
                      </button>
                    </div>
                  </article>
                ))}
              </section>
            </aside>
          </div>
          {uid &&
            chatTo &&
            accepted
              .filter((f) => f.sender === chatTo || f.recipient === chatTo)
              .map((f) => (
                <FriendChat
                  key={`${uid}:${f.id}`}
                  userId={uid}
                  friendId={chatTo}
                  friendshipId={f.id}
                  name={name(chatTo)}
                  onClose={() => setChatTo(null)}
                />
              ))}
          {inviteTo && (
            <div
              className="friends-modal"
              role="dialog"
              aria-modal="true"
              aria-labelledby="invite-title"
              onKeyDown={(e) => {
                if (e.key === "Escape" && !busy) setInviteTo(null);
              }}
            >
              <form
                className="glass-card"
                onSubmit={(e) => {
                  e.preventDefault();
                  void action(async () => {
                    await socialRpc("nv_invite", {
                      p_recipient: inviteTo,
                      p_address: address.trim(),
                      p_version: version.trim(),
                    });
                    setInviteTo(null);
                  }, "Invitación enviada.");
                }}
              >
                <h2 id="invite-title">Invitar a {name(inviteTo)}</h2>
                <p>Comparte la dirección de un servidor al que ambos podáis conectaros.</p>
                <label>
                  Servidor o IP:puerto
                  <input
                    autoFocus
                    required
                    maxLength={255}
                    value={address}
                    onChange={(e) => setAddress(e.target.value)}
                    placeholder="play.ejemplo.net"
                  />
                </label>
                <label>
                  Versión de Minecraft
                  <input
                    required
                    maxLength={40}
                    value={version}
                    onChange={(e) => setVersion(e.target.value)}
                    placeholder="1.21.1"
                  />
                </label>
                <small>
                  Una invitación no abre puertos ni hace accesible una partida LAN desde Internet.
                </small>
                {error && <p role="alert">{error}</p>}
                <div>
                  <button type="button" disabled={busy} onClick={() => setInviteTo(null)}>
                    Cancelar
                  </button>
                  <button className="friends-primary" disabled={busy}>
                    Enviar invitación
                  </button>
                </div>
              </form>
            </div>
          )}
        </>
      )}
      {social.session && settingsFor === social.session.user.id && (
        <AccountSecurity key={social.session.user.id} onClose={() => setSettingsFor(null)} />
      )}
      {flyingPlanes.map((p) => (
        <div
          key={p.id}
          className="flying-plane-wrapper"
          style={{
            left: `${p.startX}px`,
            top: `${p.startY}px`,
            ["--target-x" as string]: `${p.targetX}px`,
            ["--target-y" as string]: `${p.targetY}px`,
          }}
        >
          <div className="flying-plane">
            <PaperPlaneGraphic />
            <div className="flying-plane__trail-line" />
          </div>
          <div className="flying-plane__puff" />
        </div>
      ))}
    </PageScene>
  );
}
