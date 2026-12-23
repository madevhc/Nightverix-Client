import { categoryLabel, ModResult, modPageUrl } from "../../lib/modCatalog";

export function ModCard({
  mod,
  installed,
  installing,
  canInstall,
  onInstall,
  onUninstall,
}: {
  mod: ModResult;
  installed: boolean;
  installing: boolean;
  canInstall: boolean;
  onInstall: () => void;
  onUninstall: () => void;
}) {
  const downloadsFormatted =
    mod.downloads >= 1_000_000
      ? `${(mod.downloads / 1_000_000).toFixed(1)}M`
      : mod.downloads >= 1_000
        ? `${(mod.downloads / 1_000).toFixed(0)}K`
        : String(mod.downloads);

  const clientIcon = mod.clientSide === "required" || mod.clientSide === "optional" ? "💻" : null;
  const serverIcon = mod.serverSide === "required" || mod.serverSide === "optional" ? "🖥" : null;

  return (
    <div className={`mods__card ${installed ? "mods__card--installed" : ""}`}>
      <div className="mods__card-icon">
        {mod.iconUrl ? (
          <img src={mod.iconUrl} alt="" loading="lazy" width={44} height={44} />
        ) : (
          <DefaultModIcon />
        )}
      </div>

      <div className="mods__card-info">
        <div className="mods__card-title-row">
          <a
            href={modPageUrl(mod)}
            target="_blank"
            rel="noopener noreferrer"
            className="mods__card-title"
          >
            {mod.title}
          </a>
          <span className="mods__card-author">por {mod.author}</span>
        </div>

        <p className="mods__card-desc">{mod.description}</p>

        <div className="mods__card-meta">
          <span title="Descargas">⬇ {downloadsFormatted}</span>
          {clientIcon && <span title="Cliente">{clientIcon} Cliente</span>}
          {serverIcon && <span title="Servidor">{serverIcon} Servidor</span>}
          {mod.categories.slice(0, 3).map((cat) => (
            <span key={cat} className="mods__tag">
              {categoryLabel(cat)}
            </span>
          ))}
        </div>
      </div>

      <div className="mods__card-actions">
        <a className="mods__view" href={modPageUrl(mod)} target="_blank" rel="noopener noreferrer">
          Ver ↗
        </a>
        <button
          type="button"
          className={`mods__card-btn ${installed ? "mods__card-btn--uninstall" : ""}`}
          onClick={installed ? onUninstall : onInstall}
          disabled={!canInstall || installing}
          title={
            !canInstall ? "Elige una instancia primero" : installed ? "Quitar mod" : "Instalar mod"
          }
        >
          {installing ? "Instalando…" : installed ? "Quitar mod" : "↓ Instalar"}
        </button>
        {installed && <span className="mods__installed-state">✓ Instalado</span>}
      </div>
    </div>
  );
}

export function DefaultModIcon() {
  return (
    <svg width="28" height="28" viewBox="0 0 24 24" fill="none">
      <rect x="3" y="3" width="18" height="18" rx="4" stroke="currentColor" strokeWidth="1.4" />
      <path d="M8 12h8M12 8v8" stroke="currentColor" strokeWidth="1.4" strokeLinecap="round" />
    </svg>
  );
}
