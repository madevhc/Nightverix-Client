import { useEffect, useState } from "react";
import { invoke } from "@tauri-apps/api/core";
import { Button } from "../ui/Button";
import { Card } from "../ui/Card";
import { SkinPreview } from "../SkinPreview";
import { Instance, listInstances, PublicAccount } from "../../api";
import { useRunningInstances } from "../../context/RunningInstancesContext";
import { SkinManager } from "./SkinManager";
import { SkinLibrary } from "./SkinLibrary";

export function LocalSkinStudio() {
  const [username, setUsername] = useState("Jugador");
  const [refreshSignal, setRefreshSignal] = useState(0);
  const [instances, setInstances] = useState<Instance[]>([]);
  const [enabled, setEnabled] = useState<Record<string, boolean>>({});
  const [ready, setReady] = useState(false);
  const [busy, setBusy] = useState<string | null>(null);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");
  const { isRunning } = useRunningInstances();
  const localAccount: PublicAccount = { id: "nightverix-local", mcUuid: "", username };
  async function refreshInstances() {
    const [list, states] = await Promise.all([
      listInstances(),
      invoke<{ instanceId: string; enabled: boolean }[]>("get_local_skin_instances"),
    ]);
    setInstances(list);
    setEnabled(Object.fromEntries(states.map((s) => [s.instanceId, s.enabled])));
    setReady(true);
  }
  useEffect(() => {
    void refreshInstances().catch((e) => setError(String(e)));
    const readName = () => {
      void invoke<string>("get_offline_username")
        .then(setUsername)
        .catch((e) => setError(String(e)));
    };
    readName();
    window.addEventListener("nightverix-local-profile-changed", readName);
    return () => window.removeEventListener("nightverix-local-profile-changed", readName);
  }, []);
  async function toggle(id: string) {
    setBusy(id);
    setError("");
    setMessage("");
    try {
      await invoke("set_local_skin_instance", { instanceId: id, enabled: !enabled[id] });
      setMessage(
        enabled[id]
          ? "Integración desactivada."
          : "Preparado: tu skin se aplicará al iniciar esta instancia con el perfil local.",
      );
      await refreshInstances();
    } catch (e) {
      setError(String(e));
    } finally {
      setBusy(null);
    }
  }
  return (
    <section className="local-skin-studio">
      <div className="account-studio__intro">
        <span className="account-studio__eyebrow">TU ESTILO, TAMBIÉN EN LOCAL</span>
        <h2>Tu guardarropa local</h2>
        <p>
          Sube tu skin, elige el modelo y guarda tus favoritas. No necesitas una cuenta Microsoft.
        </p>
      </div>
      <div className="local-skin-studio__grid">
        <Card className="local-skin-studio__preview" padding="lg">
          <span className="account-studio__eyebrow">{username}</span>
          <div>
            <SkinPreview key={refreshSignal} accountId={localAccount.id} username={username} />
          </div>
          <small>Arrastra para girar · cambios en la próxima partida</small>
        </Card>
        <div className="local-skin-studio__tools">
          <SkinManager
            account={localAccount}
            refreshSignal={refreshSignal}
            onChanged={() => setRefreshSignal((n) => n + 1)}
          />
          <SkinLibrary account={localAccount} onWorn={() => setRefreshSignal((n) => n + 1)} />
        </div>
      </div>
      <Card className="local-skin-studio__instances" padding="lg">
        <h2>Ver mi skin dentro de Minecraft</h2>
        <p>
          Activa CustomSkinLoader en las instancias que quieras usar. La primera activación descarga
          el mod; después funciona sin conexión.
        </p>
        <p>
          La skin se verá en tu equipo. Los demás jugadores no la reciben automáticamente. Vanilla
          requiere cambiar a una instancia con un cargador compatible.
        </p>
        {error && (
          <p role="alert" className="account-hero__error">
            {error}
          </p>
        )}
        {message && <p role="status">{message}</p>}
        {ready && !instances.length && (
          <p>Crea y descarga una instancia desde Biblioteca para empezar.</p>
        )}
        {instances.map((i) => {
          const compatible = ["fabric", "forge", "neoforge"].includes(i.loader);
          return (
            <div className="local-skin-studio__instance" key={i.id}>
              <div>
                <strong>{i.name}</strong>
                <small>
                  {i.loader} · {i.versionId}
                  {isRunning(i.id)
                    ? " · En ejecución"
                    : !i.installed
                      ? " · Sin descargar"
                      : !compatible
                        ? " · Requiere Fabric, Forge o NeoForge"
                        : ""}
                </small>
              </div>
              <Button
                variant={enabled[i.id] ? "secondary" : "primary"}
                size="sm"
                disabled={
                  !!busy ||
                  !ready ||
                  isRunning(i.id) ||
                  (!enabled[i.id] && (!compatible || !i.installed))
                }
                onClick={() => void toggle(i.id)}
              >
                {busy === i.id
                  ? "Preparando…"
                  : enabled[i.id]
                    ? "Desactivar"
                    : "Activar skin local"}
              </Button>
            </div>
          );
        })}
      </Card>
    </section>
  );
}
