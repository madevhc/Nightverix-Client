import { useEffect, useState } from "react";
import { invoke } from "@tauri-apps/api/core";
import { listen } from "@tauri-apps/api/event";
import { open, save } from "@tauri-apps/plugin-dialog";
import { Instance } from "../api";
import { Button } from "./ui/Button";
import "./InstanceTransfer.css";

interface PackInfo {
  format: string;
  name: string;
  versionId: string;
  loader: string;
  loaderVersion: string | null;
  fileCount: number;
  unpackedBytes: number;
  downloads: number;
  optionalFiles: number;
  worlds: number;
  warnings: string[];
}

interface Progress {
  detail: string;
  current: number;
  total: number;
}

const FORMATS = {
  zip: "ZIP · copia completa",
  modrinth: "Modrinth · .mrpack",
  curseforge: "CurseForge · .zip",
};

export function InstanceTransfer({
  instances,
  downloadingId,
  isRunning,
  onImported,
}: {
  instances: Instance[];
  downloadingId: string | null;
  isRunning: (id: string) => boolean;
  onImported: (instance: Instance, prepare: boolean) => Promise<void>;
}) {
  const [mode, setMode] = useState<"import" | "export" | null>(null);
  const [path, setPath] = useState("");
  const [pack, setPack] = useState<PackInfo | null>(null);
  const [name, setName] = useState("");
  const [version, setVersion] = useState("");
  const [loader, setLoader] = useState("vanilla");
  const [loaderVersion, setLoaderVersion] = useState("");
  const [optional, setOptional] = useState(true);
  const [prepare, setPrepare] = useState(true);
  const [selected, setSelected] = useState("");
  const [format, setFormat] = useState<keyof typeof FORMATS>("zip");
  const [worlds, setWorlds] = useState(true);
  const [busy, setBusy] = useState(false);
  const [progress, setProgress] = useState<Progress | null>(null);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  useEffect(() => {
    const unlisten = listen<Progress>("pack-progress", (e) => setProgress(e.payload));
    return () => {
      void unlisten.then((f) => f());
    };
  }, []);
  function begin(next: "import" | "export") {
    setError("");
    setSuccess("");
    setProgress(null);
    setPack(null);
    setPath("");
    setOptional(true);
    setWorlds(true);
    setPrepare(true);
    setSelected(instances.find((i) => !isRunning(i.id) && i.id !== downloadingId)?.id ?? "");
    setMode(next);
  }
  async function pick() {
    setError("");
    setBusy(true);
    try {
      const result = await open({
        title: "Importar instancia",
        multiple: false,
        filters: [{ name: "Instancias y modpacks", extensions: ["zip", "mrpack"] }],
      });
      if (!result || Array.isArray(result)) return;
      setBusy(true);
      setPack(null);
      setProgress({ detail: "Leyendo el paquete…", current: 0, total: 0 });
      const info = await invoke<PackInfo>("inspect_instance_pack", { path: result });
      setPath(result);
      setPack(info);
      setName(info.name);
      setVersion(info.versionId);
      setLoader(info.loader);
      setLoaderVersion(info.loaderVersion ?? "");
    } catch (e) {
      setError(String(e));
    } finally {
      setBusy(false);
      setProgress(null);
    }
  }
  async function importPack() {
    if (!pack || busy) return;
    setBusy(true);
    setError("");
    try {
      const instance = await invoke<Instance>("import_instance_pack", {
        path,
        options: {
          name: name.trim(),
          versionId: version.trim(),
          loader,
          loaderVersion: loader === "vanilla" ? null : loaderVersion.trim(),
          includeOptional: optional,
        },
      });
      setMode(null);
      setSuccess(
        `«${instance.name}» importada como instancia nueva.${prepare && downloadingId === null ? " Preparando Minecraft…" : " Pulsa Descargar cuando quieras preparar Minecraft."}`,
      );
      await onImported(instance, prepare && downloadingId === null);
    } catch (e) {
      setError(String(e));
    } finally {
      setBusy(false);
      setProgress(null);
    }
  }
  async function exportPack() {
    const instance = instances.find((i) => i.id === selected);
    if (!instance || busy) return;
    setError("");
    setBusy(true);
    try {
      const ext = format === "modrinth" ? "mrpack" : "zip";
      const stem =
        instance.name.replace(/[<>:"/\\|?*\x00-\x1f]/g, "-").replace(/[. ]+$/, "") || "instancia";
      const output = await save({
        title: "Guardar copia de la instancia",
        defaultPath: `${stem}-${format}.${ext}`,
        filters: [{ name: FORMATS[format], extensions: [ext] }],
      });
      if (!output) return;
      setBusy(true);
      setProgress({ detail: "Preparando la exportación…", current: 0, total: 0 });
      await invoke("export_instance_pack", {
        instanceId: selected,
        path: output,
        format,
        includeWorlds: worlds,
      });
      setMode(null);
      setSuccess(`Copia guardada en ${output}`);
    } catch (e) {
      setError(String(e));
    } finally {
      setBusy(false);
      setProgress(null);
    }
  }
  const metadataLocked = !!pack?.versionId;
  const canImport =
    !!pack && name.trim() && version.trim() && (loader === "vanilla" || loaderVersion.trim());
  const selectedBusy = selected === downloadingId || isRunning(selected);
  return (
    <>
      <div className="instance-transfer__toolbar">
        <span>Lleva tus partidas contigo</span>
        <div>
          <Button variant="secondary" size="sm" disabled={busy} onClick={() => begin("import")}>
            ↓ Importar
          </Button>
          <Button
            variant="secondary"
            size="sm"
            disabled={busy || !instances.length}
            onClick={() => begin("export")}
          >
            ↑ Exportar
          </Button>
        </div>
      </div>
      {success && (
        <p className="instance-transfer__success" role="status">
          {success}
        </p>
      )}
      {mode && (
        <div
          className="instance-transfer__overlay"
          onKeyDown={(e) => {
            if (e.key === "Escape" && !busy) setMode(null);
          }}
        >
          <section
            className="instance-transfer__dialog"
            role="dialog"
            aria-modal="true"
            aria-labelledby="transfer-title"
          >
            <header>
              <span className="instance-transfer__eyebrow">BIBLIOTECA · TRANSFERENCIAS</span>
              <h2 id="transfer-title">
                {mode === "import" ? "Trae tu próxima aventura" : "Guarda tu mundo, a tu manera"}
              </h2>
              <p>
                {mode === "import"
                  ? "CurseForge, Modrinth o una copia ZIP. Cada importación crea una instancia nueva."
                  : "Elige el formato y conserva tus ajustes, mods y partidas."}
              </p>
            </header>
            {mode === "import" ? (
              <>
                <Button variant="secondary" disabled={busy} onClick={() => void pick()}>
                  {pack ? "Elegir otro archivo" : "Elegir ZIP o MRPACK"}
                </Button>
                {pack && (
                  <>
                    <div className="instance-transfer__summary">
                      <strong>{FORMATS[pack.format as keyof typeof FORMATS] ?? pack.format}</strong>
                      <span>
                        {pack.fileCount.toLocaleString()} archivos ·{" "}
                        {(pack.unpackedBytes / 1024 / 1024).toFixed(1)} MB dentro del ZIP
                      </span>
                      <span>
                        {pack.downloads} descargas · {pack.worlds} carpetas de mundos
                      </span>
                    </div>
                    <label>
                      Nombre de la nueva instancia
                      <input
                        disabled={busy}
                        value={name}
                        maxLength={100}
                        onChange={(e) => setName(e.target.value)}
                      />
                    </label>
                    <div className="instance-transfer__fields">
                      <label>
                        Minecraft
                        <input
                          disabled={busy || metadataLocked}
                          value={version}
                          placeholder="1.21.1"
                          onChange={(e) => setVersion(e.target.value)}
                        />
                      </label>
                      <label>
                        Cargador
                        <select
                          disabled={busy || metadataLocked}
                          value={loader}
                          onChange={(e) => setLoader(e.target.value)}
                        >
                          <option value="vanilla">Vanilla</option>
                          <option value="fabric">Fabric</option>
                          <option value="forge">Forge</option>
                          <option value="neoforge">NeoForge</option>
                        </select>
                      </label>
                    </div>
                    {loader !== "vanilla" && (
                      <label>
                        Versión exacta del cargador
                        <input
                          disabled={busy || !!pack.loaderVersion}
                          value={loaderVersion}
                          placeholder={
                            loader === "fabric" ? "0.16.14" : "Versión indicada por el pack"
                          }
                          onChange={(e) => setLoaderVersion(e.target.value)}
                        />
                      </label>
                    )}
                    {pack.optionalFiles > 0 && (
                      <label className="instance-transfer__check">
                        <input
                          type="checkbox"
                          disabled={busy}
                          checked={optional}
                          onChange={(e) => setOptional(e.target.checked)}
                        />
                        Incluir {pack.optionalFiles} archivos opcionales
                      </label>
                    )}
                    <label className="instance-transfer__check">
                      <input
                        type="checkbox"
                        disabled={busy || downloadingId !== null}
                        checked={prepare && downloadingId === null}
                        onChange={(e) => setPrepare(e.target.checked)}
                      />
                      Descargar Minecraft y preparar el cargador al terminar
                    </label>
                    {pack.warnings.map((w) => (
                      <p className="instance-transfer__hint" key={w}>
                        {w}
                      </p>
                    ))}
                  </>
                )}
              </>
            ) : (
              <>
                <label>
                  Instancia
                  <select
                    value={selected}
                    disabled={busy}
                    onChange={(e) => setSelected(e.target.value)}
                  >
                    <option value="" disabled>
                      Selecciona una instancia
                    </option>
                    {instances.map((i) => (
                      <option
                        key={i.id}
                        value={i.id}
                        disabled={isRunning(i.id) || i.id === downloadingId}
                      >
                        {i.name} · {i.versionId}
                        {isRunning(i.id)
                          ? " · Cierra Minecraft"
                          : i.id === downloadingId
                            ? " · Descargando"
                            : ""}
                      </option>
                    ))}
                  </select>
                </label>
                <div className="instance-transfer__formats">
                  {Object.entries(FORMATS).map(([id, title]) => (
                    <button
                      type="button"
                      key={id}
                      disabled={busy}
                      aria-pressed={format === id}
                      onClick={() => setFormat(id as keyof typeof FORMATS)}
                    >
                      <strong>{title}</strong>
                      <small>
                        {id === "zip"
                          ? "Copia local, sin consultar catálogos."
                          : "Manifiesto compatible y archivos adicionales."}
                      </small>
                    </button>
                  ))}
                </div>
                <label className="instance-transfer__check">
                  <input
                    type="checkbox"
                    disabled={busy}
                    checked={worlds}
                    onChange={(e) => setWorlds(e.target.checked)}
                  />
                  Incluir todos los mundos guardados
                </label>
                <p className="instance-transfer__hint">
                  Incluye mods, ajustes, recursos y capturas. Omite las cuentas del launcher, cachés
                  y registros. Cierra Minecraft para copiar los mundos.
                </p>
                {format !== "zip" && (
                  <p className="instance-transfer__hint">
                    Necesita Internet para identificar archivos del catálogo. Los demás se incluyen
                    en overrides. Comprueba los permisos de distribución antes de publicar la copia.
                  </p>
                )}
              </>
            )}
            {error && (
              <p className="instance-transfer__error" role="alert">
                {error}
              </p>
            )}
            {busy && (
              <div className="instance-transfer__progress" role="status">
                <span>{progress?.detail ?? "Preparando…"}</span>
                <progress
                  max={progress?.total || undefined}
                  value={progress?.total ? progress.current : undefined}
                />
                <small>No cierres el launcher mientras se transfieren los archivos.</small>
              </div>
            )}
            <footer>
              <Button variant="ghost" disabled={busy} onClick={() => setMode(null)}>
                Cancelar
              </Button>
              <Button
                variant="primary"
                disabled={busy || (mode === "import" ? !canImport : !selected || selectedBusy)}
                onClick={() => void (mode === "import" ? importPack() : exportPack())}
              >
                {busy ? "En curso…" : mode === "import" ? "Importar instancia" : "Guardar copia"}
              </Button>
            </footer>
          </section>
        </div>
      )}
    </>
  );
}
