import { useEffect, useState } from "react";
import { Button } from "../ui/Button";
import { Card } from "../ui/Card";
import {
  PublicAccount,
  SkinAndCapes,
  SkinVariant,
  getSkinInfo,
  hideCape,
  pickSkinFile,
  resetSkin,
  setActiveCape,
  setSkinVariant,
  uploadSkin,
} from "../../api";

export function SkinManager({
  account,
  refreshSignal,
  onChanged,
}: {
  account: PublicAccount;
  refreshSignal?: number;
  onChanged?: () => void;
}) {
  const [data, setData] = useState<SkinAndCapes | null>(null);
  const [variant, setVariant] = useState<SkinVariant>("classic");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function refresh() {
    try {
      const info = await getSkinInfo(account.id);
      setData(info);
      setVariant(info.skin.variant);
      setError(null);
    } catch (err) {
      setError(String(err));
    }
  }

  useEffect(() => {
    setData(null);
    void refresh();
  }, [account.id, refreshSignal]);

  async function runAction(action: () => Promise<SkinAndCapes | void>) {
    setBusy(true);
    setError(null);
    try {
      const result = await action();
      if (result) setData(result);
      else await refresh();
      onChanged?.();
    } catch (err) {
      setError(String(err));
    } finally {
      setBusy(false);
    }
  }

  async function handleVariantChange(next: SkinVariant) {
    setVariant(next);
    if (!data?.skin.url) return;
    await runAction(() => setSkinVariant(account.id, next));
  }

  async function handleUpload() {
    const filePath = await pickSkinFile();
    if (!filePath) return;
    await runAction(() => uploadSkin(account.id, filePath, variant));
  }

  async function handleReset() {
    await runAction(() => resetSkin(account.id));
  }

  async function handleCape(capeId: string | null) {
    await runAction(() => (capeId ? setActiveCape(account.id, capeId) : hideCape(account.id)));
  }

  const noCapeActive = data ? data.capes.every((c) => !c.active) : true;

  return (
    <Card className="skin-card" padding="lg">
      <div className="skin-card__header">
        <h2>Tu skin</h2>
        <div className="skin-card__variant">
          <button
            type="button"
            className={variant === "classic" ? "is-active" : ""}
            onClick={() => handleVariantChange("classic")}
            disabled={busy}
          >
            Clásico
          </button>
          <button
            type="button"
            className={variant === "slim" ? "is-active" : ""}
            onClick={() => handleVariantChange("slim")}
            disabled={busy}
          >
            Slim
          </button>
        </div>
      </div>

      <div className="skin-card__body">
        <div className="skin-card__preview">
          {data?.skin.url ? (
            <img src={data.skin.url} alt="Tu skin actual" />
          ) : (
            <span className="skin-card__preview-empty">Skin por defecto</span>
          )}
        </div>

        <div className="skin-card__panel">
          <div className="skin-card__actions">
            <Button variant="primary" size="sm" onClick={handleUpload} disabled={busy}>
              {account.id === "nightverix-local" ? "Elegir skin (PNG)" : "Subir skin (PNG)"}
            </Button>
            <Button variant="ghost" size="sm" onClick={handleReset} disabled={busy}>
              Restablecer
            </Button>
          </div>

          {data && data.capes.length > 0 && (
            <div className="skin-card__capes">
              <span className="skin-card__capes-label">Capa</span>
              <div className="skin-card__capes-list">
                <button
                  type="button"
                  className={noCapeActive ? "is-active" : ""}
                  onClick={() => handleCape(null)}
                  disabled={busy}
                >
                  Ninguna
                </button>
                {data.capes.map((cape) => (
                  <button
                    key={cape.id}
                    type="button"
                    className={cape.active ? "is-active" : ""}
                    onClick={() => handleCape(cape.id)}
                    disabled={busy}
                  >
                    {cape.alias || "Capa"}
                  </button>
                ))}
              </div>
            </div>
          )}

          {error && <p className="skin-card__error">{error}</p>}
        </div>
      </div>
    </Card>
  );
}
