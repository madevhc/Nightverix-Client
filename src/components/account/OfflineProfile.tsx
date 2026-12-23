import { useEffect, useState } from "react";
import { invoke } from "@tauri-apps/api/core";
import { Button } from "../ui/Button";
import { Card } from "../ui/Card";
import { LocalSkinStudio } from "./LocalSkinStudio";

export function OfflineProfile({
  microsoftActive = false,
  onSwitch,
}: {
  microsoftActive?: boolean;
  onSwitch?: () => Promise<void>;
}) {
  const [name, setName] = useState("");
  const [ready, setReady] = useState(false);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");

  useEffect(() => {
    let alive = true;
    invoke<string>("get_offline_username")
      .then((value) => {
        if (alive) setName(value);
      })
      .catch((err) => {
        if (alive) setError(String(err));
      })
      .finally(() => {
        if (alive) setReady(true);
      });
    return () => {
      alive = false;
    };
  }, []);

  async function save(switchToLocal = false) {
    setBusy(true);
    setError("");
    setMessage("");
    try {
      const saved = await invoke<string>("set_offline_username", { username: name.trim() });
      setName(saved);
      window.dispatchEvent(new Event("nightverix-local-profile-changed"));
      if (switchToLocal && onSwitch) await onSwitch();
      setMessage(
        `Nombre guardado: ${saved}. Se usará al iniciar la próxima partida sin cuenta Microsoft.`,
      );
    } catch (err) {
      setError(String(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <Card className="offline-profile" padding="lg">
        <form
          className="login-flow__demo"
          onSubmit={(event) => {
            event.preventDefault();
            void save();
          }}
        >
          <span className="account-studio__eyebrow">JUEGO LOCAL</span>
          <h2>Tu perfil local</h2>
          <p>
            Elige tu nombre para jugar sin iniciar sesión. Los servidores que verifican cuentas
            requieren Microsoft.
          </p>
          <label htmlFor="offline-username">Nombre de jugador</label>
          <input
            id="offline-username"
            value={name}
            minLength={3}
            maxLength={16}
            pattern="[A-Za-z0-9_]{3,16}"
            required
            autoComplete="off"
            spellCheck={false}
            disabled={!ready || busy}
            aria-describedby="offline-name-hint"
            onChange={(event) => {
              setName(event.target.value);
              setMessage("");
              setError("");
            }}
          />
          <p id="offline-name-hint">
            De 3 a 16 letras A-Z, números o _. Cambiar el nombre cambia tu identidad local; puedes
            aparecer con otro inventario o progreso.
          </p>
          <Button type="submit" disabled={!ready || busy}>
            Guardar nombre
          </Button>
          {microsoftActive && (
            <>
              <p>
                Ahora se usa tu cuenta Microsoft. Para jugar con este nombre, cambia al perfil
                local.
              </p>
              <Button
                type="button"
                disabled={!ready || busy || !/^[A-Za-z0-9_]{3,16}$/.test(name.trim())}
                onClick={() => void save(true)}
              >
                Usar perfil local
              </Button>
            </>
          )}
          {message && <p role="status">{message}</p>}
          {error && (
            <p role="alert" className="account-hero__error">
              {error}
            </p>
          )}
          <details>
            <summary>Conectar por LAN o a un servidor</summary>
            <p>
              En Minecraft, entra en Multijugador → Conexión directa e introduce IP:puerto del
              anfitrión. Así no dependes de la detección automática LAN. Normalmente conectarte no
              requiere administrador.
            </p>
            <p>
              Si tú abres el mundo a LAN, Windows puede pedir permiso para recibir conexiones. Ese
              permiso depende del firewall y de las políticas del equipo; el launcher no puede
              concederlo. Usa otro equipo autorizado como anfitrión si este bloquea las conexiones.
            </p>
            <p>
              El servidor debe admitir perfiles sin autenticar para aceptar tu perfil local. Usa un
              nombre distinto al de los demás jugadores.
            </p>
          </details>
        </form>
      </Card>
      <LocalSkinStudio />
    </>
  );
}
