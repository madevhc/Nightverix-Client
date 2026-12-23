import { useEffect, useState } from "react";
import { Button } from "../ui/Button";
import { Card } from "../ui/Card";
import {
  PublicAccount,
  SavedSkin,
  SkinVariant,
  addCurrentSkinToLibrary,
  addSkinToLibraryFromFile,
  deleteSavedSkin,
  listSavedSkins,
  pickSkinFile,
  renameSavedSkin,
  wearSavedSkin,
} from "../../api";
import { TrashIcon } from "./AccountIcons";

export function SkinLibrary({ account, onWorn }: { account: PublicAccount; onWorn: () => void }) {
  const [skins, setSkins] = useState<SavedSkin[]>([]);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const [showAdd, setShowAdd] = useState(false);
  const [addBusy, setAddBusy] = useState(false);
  const [pickedFile, setPickedFile] = useState<string | null>(null);
  const [newName, setNewName] = useState("");
  const [newVariant, setNewVariant] = useState<SkinVariant>("classic");

  const [renamingId, setRenamingId] = useState<string | null>(null);
  const [renameValue, setRenameValue] = useState("");

  async function refresh() {
    try {
      setSkins(await listSavedSkins(account.id));
      setError(null);
    } catch (err) {
      setError(String(err));
    }
  }

  useEffect(() => {
    setSkins([]);
    void refresh();
  }, [account.id]);

  async function handlePickFile() {
    const filePath = await pickSkinFile();
    if (!filePath) return;
    const base = filePath.split(/[\\/]/).pop() ?? "Skin";
    setPickedFile(filePath);
    setNewName(base.replace(/\.png$/i, ""));
    setNewVariant("classic");
    setShowAdd(true);
  }

  function cancelAdd() {
    setShowAdd(false);
    setPickedFile(null);
    setNewName("");
  }

  async function handleSaveNew() {
    if (!pickedFile || !newName.trim()) return;
    setAddBusy(true);
    setError(null);
    try {
      await addSkinToLibraryFromFile(account.id, pickedFile, newName.trim(), newVariant);
      cancelAdd();
      await refresh();
    } catch (err) {
      setError(String(err));
    } finally {
      setAddBusy(false);
    }
  }

  async function handleSaveCurrent() {
    setAddBusy(true);
    setError(null);
    try {
      const name = `${account.username} · ${new Date().toLocaleDateString()}`;
      await addCurrentSkinToLibrary(account.id, name);
      await refresh();
    } catch (err) {
      setError(String(err));
    } finally {
      setAddBusy(false);
    }
  }

  async function handleWear(skin: SavedSkin) {
    setBusyId(skin.id);
    setError(null);
    try {
      await wearSavedSkin(account.id, skin.id);
      onWorn();
    } catch (err) {
      setError(String(err));
    } finally {
      setBusyId(null);
    }
  }

  async function handleDelete(skin: SavedSkin) {
    setBusyId(skin.id);
    setError(null);
    try {
      await deleteSavedSkin(account.id, skin.id);
      await refresh();
    } catch (err) {
      setError(String(err));
    } finally {
      setBusyId(null);
    }
  }

  function startRename(skin: SavedSkin) {
    setRenamingId(skin.id);
    setRenameValue(skin.name);
  }

  async function commitRename(skin: SavedSkin) {
    const name = renameValue.trim();
    setRenamingId(null);
    if (!name || name === skin.name) return;
    try {
      await renameSavedSkin(account.id, skin.id, name);
      await refresh();
    } catch (err) {
      setError(String(err));
    }
  }

  return (
    <Card className="skin-library" padding="lg">
      <div className="skin-library__header">
        <h2>Biblioteca de skins</h2>
        <div className="skin-library__header-actions">
          <Button variant="ghost" size="sm" onClick={handleSaveCurrent} disabled={addBusy}>
            Guardar la actual
          </Button>
          <Button variant="secondary" size="sm" onClick={handlePickFile} disabled={addBusy}>
            + Agregar PNG
          </Button>
        </div>
      </div>

      {showAdd && (
        <div className="skin-library__add">
          <input
            type="text"
            value={newName}
            onChange={(e) => setNewName(e.target.value)}
            placeholder="Nombre de la skin"
            autoFocus
          />
          <div className="skin-card__variant">
            <button
              type="button"
              className={newVariant === "classic" ? "is-active" : ""}
              onClick={() => setNewVariant("classic")}
            >
              Clásico
            </button>
            <button
              type="button"
              className={newVariant === "slim" ? "is-active" : ""}
              onClick={() => setNewVariant("slim")}
            >
              Slim
            </button>
          </div>
          <Button
            variant="primary"
            size="sm"
            onClick={handleSaveNew}
            disabled={addBusy || !newName.trim()}
          >
            Guardar
          </Button>
          <Button variant="ghost" size="sm" onClick={cancelAdd} disabled={addBusy}>
            Cancelar
          </Button>
        </div>
      )}

      {error && <p className="skin-card__error">{error}</p>}

      {skins.length === 0 ? (
        <p className="skin-library__empty">
          Todavía no guardaste ninguna skin acá. Agregá un PNG o guardá la que tenés puesta ahora
          para poder volver a ella cuando quieras.
        </p>
      ) : (
        <div className="skin-library__grid">
          {skins.map((skin) => (
            <div key={skin.id} className="skin-library__item">
              <div className="skin-library__preview">
                <img src={skin.imageDataUrl} alt={skin.name} />
              </div>

              {renamingId === skin.id ? (
                <input
                  type="text"
                  className="skin-library__rename"
                  value={renameValue}
                  autoFocus
                  onChange={(e) => setRenameValue(e.target.value)}
                  onBlur={() => commitRename(skin)}
                  onKeyDown={(e) => {
                    if (e.key === "Enter") commitRename(skin);
                    if (e.key === "Escape") setRenamingId(null);
                  }}
                />
              ) : (
                <button
                  type="button"
                  className="skin-library__name"
                  onClick={() => startRename(skin)}
                  title="Renombrar"
                >
                  {skin.name}
                </button>
              )}

              <span className="skin-library__variant-tag">
                {skin.variant === "slim" ? "Slim" : "Clásico"}
              </span>

              <div className="skin-library__actions">
                <Button
                  size="sm"
                  variant="secondary"
                  onClick={() => handleWear(skin)}
                  disabled={busyId === skin.id}
                >
                  Usar
                </Button>
                <button
                  type="button"
                  className="skin-library__delete"
                  onClick={() => handleDelete(skin)}
                  disabled={busyId === skin.id}
                  title="Eliminar de la biblioteca"
                >
                  <TrashIcon />
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </Card>
  );
}
