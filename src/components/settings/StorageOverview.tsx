import { type StorageUsage } from "../../api";

export function StorageOverview({
  usage,
  loading,
  onRefresh,
  format,
}: {
  usage: StorageUsage | null;
  loading: boolean;
  onRefresh: () => Promise<void>;
  format: (bytes: number) => string;
}) {
  const instanceBytes =
    usage?.instances.reduce((total, instance) => total + instance.bytes, 0) ?? 0;
  const segments = usage
    ? [
        { label: "Instancias", bytes: instanceBytes, color: "#6d7cff" },
        { label: "Archivos reutilizables", bytes: usage.sharedGameBytes, color: "#a970ff" },
        { label: "Caché", bytes: usage.cacheBytes, color: "#35c9c4" },
        { label: "Skins", bytes: usage.skinsBytes, color: "#f28bb8" },
        { label: "Datos del launcher", bytes: usage.launcherDataBytes, color: "#7b8094" },
      ].filter((segment) => segment.bytes > 0)
    : [];

  return (
    <div className="settings__storage" aria-live="polite">
      <div className="settings__storage-header">
        <div>
          <span className="settings__row-label">Almacenamiento de Nightverix</span>
          <span className="settings__row-hint">
            Distribución local de tus juegos, recursos y datos.
          </span>
        </div>
        <button
          type="button"
          className="settings__btn-action"
          disabled={loading}
          onClick={() => void onRefresh()}
        >
          {loading ? "Analizando…" : "↻ Actualizar"}
        </button>
      </div>
      {usage ? (
        <>
          <div className="settings__storage-hero">
            <strong>Nightverix</strong>
            <span>
              En uso: <b>{format(usage.totalBytes)}</b>
            </span>
          </div>
          <div
            className="settings__storage-bar"
            aria-label={`Uso local: ${format(usage.totalBytes)}`}
          >
            {segments.length ? (
              segments.map((segment) => (
                <i
                  key={segment.label}
                  title={`${segment.label}: ${format(segment.bytes)}`}
                  style={{ flexGrow: segment.bytes, backgroundColor: segment.color }}
                />
              ))
            ) : (
              <i className="settings__storage-empty" />
            )}
          </div>
          <div className="settings__storage-legend">
            {segments.map((segment) => (
              <span key={segment.label}>
                <i style={{ backgroundColor: segment.color }} />
                {segment.label}
                <b>{format(segment.bytes)}</b>
              </span>
            ))}
          </div>
          <div className="settings__instances-usage">
            <span className="settings__storage-subtitle">Instancias instaladas</span>
            {usage.instances.length ? (
              usage.instances.map((instance) => (
                <div className="settings__instance-usage" key={instance.id}>
                  <span title={instance.name}>{instance.name}</span>
                  <strong>{format(instance.bytes)}</strong>
                </div>
              ))
            ) : (
              <span className="settings__row-hint">Todavía no hay instancias creadas.</span>
            )}
          </div>
        </>
      ) : (
        <span className="settings__row-hint">
          {loading ? "Calculando el espacio ocupado…" : "No se pudo calcular el almacenamiento."}
        </span>
      )}
    </div>
  );
}
