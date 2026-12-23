import { FormEvent, useEffect, useRef, useState } from "react";
import { socialClient, socialError, socialRpc, useSocial } from "../../context/SocialContext";

export function AccountIcon({ type }: { type: "settings" | "logout" | "delete" }) {
  return (
    <svg
      width="18"
      height="18"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.7"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
    >
      {type === "settings" ? (
        <>
          <path d="M12 3v3m0 12v3M3 12h3m12 0h3M5.6 5.6l2.1 2.1m8.6 8.6 2.1 2.1M5.6 18.4l2.1-2.1m8.6-8.6 2.1-2.1" />
          <circle cx="12" cy="12" r="6" />
          <circle cx="12" cy="12" r="2" />
        </>
      ) : type === "logout" ? (
        <>
          <path d="M10 4H4v16h6m4-12 4 4-4 4m-6-4h12" />
        </>
      ) : (
        <>
          <path d="M3 6h18M9 6V3h6v3M5 6l1 15h12l1-15M10 10v7m4-7v7" />
        </>
      )}
    </svg>
  );
}

export function AccountSecurity({ onClose }: { onClose: () => void }) {
  const { session, blocks, profiles, refresh } = useSocial();
  const [current, setCurrent] = useState("");
  const [password, setPassword] = useState("");
  const [repeat, setRepeat] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const [deletePassword, setDeletePassword] = useState("");
  const [nonce, setNonce] = useState("");
  const [needsNonce, setNeedsNonce] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");
  const lock = useRef(false);
  const dialog = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const element = dialog.current;
    const previous = document.activeElement as HTMLElement | null;
    element?.showModal();
    return () => {
      element?.close();
      previous?.focus();
    };
  }, []);
  async function run(fn: () => Promise<void>) {
    if (lock.current) return;
    lock.current = true;
    setBusy(true);
    setError("");
    setMessage("");
    try {
      await fn();
    } catch (e) {
      setError(socialError(e));
    } finally {
      lock.current = false;
      setBusy(false);
    }
  }
  async function change(e: FormEvent) {
    e.preventDefault();
    await run(async () => {
      if (password.length < 8 || password !== repeat)
        throw new Error("Las contraseñas deben coincidir y tener al menos 8 caracteres.");
      if (password === current) throw new Error("Elige una contraseña diferente a la actual.");
      const result = await socialClient.auth.updateUser({
        password,
        current_password: current,
        ...(nonce ? { nonce } : {}),
      });
      if (result.error) {
        if (result.error.code === "reauthentication_needed") {
          const sent = await socialClient.auth.reauthenticate();
          if (sent.error) throw sent.error;
          setNeedsNonce(true);
          setMessage("Introduce el código que te hemos enviado por correo y vuelve a guardar.");
          return;
        }
        throw result.error;
      }
      setCurrent("");
      setPassword("");
      setRepeat("");
      setNonce("");
      setNeedsNonce(false);
      const closed = await socialClient.auth.signOut({ scope: "others" });
      setMessage(
        closed.error
          ? "Contraseña actualizada. No se pudieron cerrar las demás sesiones; inténtalo desde el botón inferior."
          : "Contraseña actualizada. Se ha solicitado el cierre de las demás sesiones.",
      );
    });
  }
  async function remove(e: FormEvent) {
    e.preventDefault();
    await run(async () => {
      if (confirmation !== "BORRAR") throw new Error("Escribe BORRAR para confirmar.");
      const fresh = await socialClient.auth.getSession();
      if (fresh.error || !fresh.data.session) throw new Error("Inicia sesión de nuevo.");
      const response = await fetch(
        "https://nightverixclient.netlify.app/.netlify/functions/account-security",
        {
          method: "POST",
          headers: {
            Authorization: `Bearer ${fresh.data.session.access_token}`,
            "Content-Type": "application/json",
          },
          body: JSON.stringify({ password: deletePassword, confirmation }),
          signal: AbortSignal.timeout(45000),
        },
      );
      const result = await response.json().catch(() => null);
      if (!response.ok || !result?.ok)
        throw new Error(result?.error || "No se pudo borrar la cuenta.");
      setDeletePassword("");
      await socialClient.auth.signOut({ scope: "local" });
    });
  }
  if (!session) return null;
  return (
    <dialog
      ref={dialog}
      className="account-settings-dialog"
      aria-labelledby="account-settings-title"
      onCancel={(e) => {
        e.preventDefault();
        if (!lock.current) onClose();
      }}
    >
      <section className="account-security">
        <header className="account-settings-header">
          <div>
            <span className="friends-eyebrow">CUENTA NIGHTVERIX</span>
            <h2 id="account-settings-title">Ajustes de cuenta</h2>
          </div>
          <button
            type="button"
            disabled={busy}
            onClick={onClose}
            aria-label="Cerrar ajustes de cuenta"
            autoFocus
          >
            ×
          </button>
        </header>
        <h3>Seguridad de tu cuenta</h3>
        <p className="friends-muted">
          {session.user.email} · Estas opciones afectan a tu cuenta social, no a Microsoft ni a tus
          mundos e instancias.
        </p>
        {error && (
          <div role="alert" className="friends-notice friends-notice--error">
            {error}
          </div>
        )}
        {message && (
          <div role="status" className="friends-notice">
            {message}
          </div>
        )}
        <form onSubmit={change}>
          <h3>Cambiar contraseña</h3>
          <label>
            Contraseña actual
            <input
              type="password"
              autoComplete="current-password"
              required
              maxLength={1024}
              value={current}
              onChange={(e) => setCurrent(e.target.value)}
            />
          </label>
          <label>
            Nueva contraseña
            <input
              type="password"
              autoComplete="new-password"
              required
              minLength={8}
              maxLength={128}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </label>
          <label>
            Repetir nueva contraseña
            <input
              type="password"
              autoComplete="new-password"
              required
              minLength={8}
              maxLength={128}
              value={repeat}
              onChange={(e) => setRepeat(e.target.value)}
            />
          </label>
          {needsNonce && (
            <label>
              Código enviado por correo
              <input
                autoComplete="one-time-code"
                required
                value={nonce}
                onChange={(e) => setNonce(e.target.value)}
              />
            </label>
          )}
          <button className="friends-primary" disabled={busy}>
            Guardar nueva contraseña
          </button>
        </form>
        <button
          disabled={busy}
          onClick={() =>
            void run(async () => {
              const result = await socialClient.auth.signOut({ scope: "others" });
              if (result.error) throw result.error;
              setMessage(
                "Se ha solicitado el cierre de las demás sesiones. Los tokens ya emitidos pueden seguir siendo válidos hasta su caducidad.",
              );
            })
          }
        >
          <AccountIcon type="logout" />
          Cerrar las demás sesiones
        </button>
        <details>
          <summary>Usuarios bloqueados ({blocks.length})</summary>
          {!blocks.length && <p className="friends-muted">No tienes usuarios bloqueados.</p>}
          {blocks.map((b) => (
            <div className="friend-row" key={b.blocked}>
              <strong>{profiles.find((p) => p.id === b.blocked)?.username ?? "Usuario"}</strong>
              <button
                disabled={busy}
                onClick={() =>
                  void run(async () => {
                    await socialRpc("nv_block_user", { p_user: b.blocked, p_block: false });
                    await refresh();
                    setMessage("Usuario desbloqueado. La amistad anterior no se restaura.");
                  })
                }
              >
                Desbloquear
              </button>
            </div>
          ))}
        </details>
        <details>
          <summary className="account-danger">
            <span className="account-action-label">
              <AccountIcon type="delete" />
              Eliminar cuenta social
            </span>
          </summary>
          <form onSubmit={remove}>
            <p>
              Esta acción es irreversible. Se borrarán tu cuenta Nightverix, amigos, solicitudes,
              invitaciones y conversaciones asociadas, también para tus contactos. No se borrarán
              tus archivos locales ni tu cuenta Microsoft.
            </p>
            <label>
              Contraseña actual
              <input
                type="password"
                autoComplete="current-password"
                required
                maxLength={1024}
                value={deletePassword}
                onChange={(e) => setDeletePassword(e.target.value)}
              />
            </label>
            <label>
              Escribe BORRAR para confirmar
              <input
                required
                autoComplete="off"
                pattern="BORRAR"
                value={confirmation}
                onChange={(e) => setConfirmation(e.target.value)}
              />
            </label>
            <button className="account-danger" disabled={busy || confirmation !== "BORRAR"}>
              <AccountIcon type="delete" />
              Eliminar mi cuenta definitivamente
            </button>
          </form>
        </details>
      </section>
    </dialog>
  );
}
