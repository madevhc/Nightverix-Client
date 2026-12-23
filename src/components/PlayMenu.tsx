import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { Button } from "./ui/Button";
import { Instance, supportsNightverixRuntime, supportsNightverixUi } from "../api";
import { useRunningInstances } from "../context/RunningInstancesContext";
import "./PlayMenu.css";

const LOADER_LABEL: Record<string, string> = {
  vanilla: "Vanilla",
  fabric: "Fabric",
  forge: "Forge",
  neoforge: "NeoForge",
};

const LAST_INSTANCE_KEY = "nightverix:lastInstanceId";
const GAME_INTERFACE_KEY = "nightverix:gameInterface";
const MAX_DROPDOWN_HEIGHT = 320;
const MIN_DROPDOWN_HEIGHT = 140;

type GameInterface = "none" | "nightverix" | "classic";

function loadGameInterface(): GameInterface {
  const saved = localStorage.getItem(GAME_INTERFACE_KEY);
  return saved === "nightverix" || saved === "classic" ? saved : "none";
}

export function PlayMenu({ instances }: { instances: Instance[] }) {
  const { play, isRunning, isLaunching, setActiveConsoleId } = useRunningInstances();
  const [open, setOpen] = useState(false);
  const [openAbove, setOpenAbove] = useState(false);
  const [dropdownMaxHeight, setDropdownMaxHeight] = useState(MAX_DROPDOWN_HEIGHT);
  const [lastId, setLastId] = useState<string | null>(() =>
    localStorage.getItem(LAST_INSTANCE_KEY),
  );
  const [gameInterface, setGameInterface] = useState<GameInterface>(loadGameInterface);
  const useNightverixUi = gameInterface === "classic";
  const useNightverixRuntime = gameInterface === "nightverix";
  const containerRef = useRef<HTMLDivElement>(null);

  const installed = instances.filter((i) => i.installed);
  const selected = installed.find((i) => i.id === lastId) ?? installed[0] ?? null;
  const nightverixUiAvailable = selected ? supportsNightverixUi(selected) : false;
  const nightverixRuntimeAvailable = selected ? supportsNightverixRuntime(selected) : false;

  useEffect(() => {
    function onClickOutside(e: MouseEvent) {
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) setOpen(false);
    }
    document.addEventListener("mousedown", onClickOutside);
    return () => document.removeEventListener("mousedown", onClickOutside);
  }, []);

  function openDropdown() {
    const triggerRect = containerRef.current?.getBoundingClientRect();
    if (triggerRect) {
      const statusbar = document.querySelector(".statusbar");
      const bottomBoundary = statusbar ? statusbar.getBoundingClientRect().top : window.innerHeight;
      const available = bottomBoundary - triggerRect.bottom - 16;
      const above = triggerRect.top - 56;
      const useAbove = available < MIN_DROPDOWN_HEIGHT && above > available;
      setOpenAbove(useAbove);
      setDropdownMaxHeight(
        Math.max(0, Math.min(MAX_DROPDOWN_HEIGHT, useAbove ? above : available)),
      );
    }
    setOpen(true);
  }

  useEffect(() => {
    if (!open) return;
    const onResize = () => setOpen(false);
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") setOpen(false);
    };
    window.addEventListener("resize", onResize);
    document.addEventListener("keydown", onKey);
    return () => {
      window.removeEventListener("resize", onResize);
      document.removeEventListener("keydown", onKey);
    };
  }, [open]);

  function handleSelect(instance: Instance) {
    setOpen(false);
    localStorage.setItem(LAST_INSTANCE_KEY, instance.id);
    setLastId(instance.id);
  }

  function toggleInterface(choice: GameInterface) {
    const next = gameInterface === choice ? "none" : choice;
    localStorage.setItem(GAME_INTERFACE_KEY, next);
    setGameInterface(next);
  }

  async function handleMainClick() {
    if (!selected) return;
    if (isRunning(selected.id)) {
      setActiveConsoleId(selected.id);
      return;
    }
    await play(
      selected,
      nightverixUiAvailable && useNightverixUi,
      nightverixRuntimeAvailable && useNightverixRuntime,
    );
  }

  if (!selected) {
    return (
      <div className="play-menu">
        <Link to="/library" className="btn btn--primary btn--lg play-menu__main">
          ▶ Jugar
        </Link>
      </div>
    );
  }

  const selectedRunning = isRunning(selected.id);
  const selectedLaunching = isLaunching(selected.id);

  return (
    <div className="play-menu" ref={containerRef}>
      <div className="play-menu__card">
        <div className="play-menu__eyebrow">Última instancia</div>
        <div className="play-menu__name">{selected.name}</div>
        <div className="play-menu__badges">
          <span className="play-menu__badge">
            {LOADER_LABEL[selected.loader] ?? selected.loader}
          </span>
          <span className="play-menu__badge">{selected.versionId}</span>
        </div>

        {nightverixRuntimeAvailable && (
          <button
            type="button"
            role="switch"
            aria-checked={useNightverixRuntime}
            className="play-menu__ui-toggle"
            data-active={useNightverixRuntime}
            onClick={() => toggleInterface("nightverix")}
            disabled={selectedRunning || selectedLaunching}
            title="Menú de módulos y HUD de Nightverix dentro del juego. Se abre con Mayús derecha."
          >
            <span className="play-menu__ui-toggle-knob" />
            Interfaz Nightverix <span className="play-menu__experimental">experimental</span>
          </button>
        )}

        {nightverixUiAvailable && (
          <button
            type="button"
            role="switch"
            aria-checked={useNightverixUi}
            className="play-menu__ui-toggle"
            data-active={useNightverixUi}
            onClick={() => toggleInterface("classic")}
            disabled={selectedRunning || selectedLaunching}
            title="El HUD anterior de Nightverix, como mod de Fabric. No se puede usar a la vez que la interfaz nueva."
          >
            <span className="play-menu__ui-toggle-knob" />
            HUD clásico
          </button>
        )}

        <Button
          variant="primary"
          size="lg"
          className="play-menu__main"
          onClick={handleMainClick}
          loading={selectedLaunching}
        >
          {selectedLaunching ? "Iniciando…" : selectedRunning ? "▶ Jugando…" : "▶ Jugar"}
        </Button>

        {installed.length > 1 && (
          <button
            type="button"
            className="play-menu__toggle-full"
            aria-label="Elegir instancia"
            aria-expanded={open}
            onClick={() => (open ? setOpen(false) : openDropdown())}
          >
            Elegir otra instancia
            <ChevronIcon />
          </button>
        )}
      </div>

      {open && (
        <div className={`play-menu__dropdown ${openAbove ? "play-menu__dropdown--above" : ""}`}>
          <div className="play-menu__dropdown-list" style={{ maxHeight: dropdownMaxHeight }}>
            {installed.map((i) => (
              <button
                key={i.id}
                type="button"
                className={`play-menu__item ${selected.id === i.id ? "play-menu__item--active" : ""}`}
                onClick={() => handleSelect(i)}
              >
                <span className="play-menu__item-check">
                  {selected.id === i.id ? <CheckIcon /> : null}
                </span>
                <span className="play-menu__item-text">
                  <span className="play-menu__item-name">{i.name}</span>
                  <span className="play-menu__item-sub">
                    {i.versionId} · {LOADER_LABEL[i.loader] ?? i.loader}
                  </span>
                </span>
                {isRunning(i.id) && <span className="play-menu__item-dot" title="En ejecución" />}
              </button>
            ))}
            <div className="play-menu__divider" />
            <Link
              to="/library"
              className="play-menu__item play-menu__item--link"
              onClick={() => setOpen(false)}
            >
              Ver biblioteca completa
            </Link>
          </div>
        </div>
      )}
    </div>
  );
}

function ChevronIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
      <path
        d="M6 9l6 6 6-6"
        stroke="currentColor"
        strokeWidth="1.8"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}

function CheckIcon() {
  return (
    <svg width="13" height="13" viewBox="0 0 24 24" fill="none">
      <path
        d="M5 13l4.5 4.5L19 8"
        stroke="currentColor"
        strokeWidth="2.2"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}
