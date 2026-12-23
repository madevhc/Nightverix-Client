import { useState } from "react";
import { Button } from "../ui/Button";
import { SplashIntro } from "./SplashIntro";
import { useTheme } from "../../context/ThemeProvider";
import { ACCENT_PRESETS, type ThemeMode } from "../../styles/tokens";
import "../../routes/Settings.css";
import "./Onboarding.css";

const THEME_OPTIONS: { value: ThemeMode; label: string }[] = [
  { value: "dark", label: "Oscuro" },
  { value: "light", label: "Claro" },
  { value: "system", label: "Sistema" },
];

export function Onboarding({ onDone }: { onDone: () => void }) {
  const { mode, setMode, accentHue, setAccentHue } = useTheme();
  const [introDone, setIntroDone] = useState(false);

  if (!introDone) {
    return <SplashIntro onFinished={() => setIntroDone(true)} />;
  }

  return (
    <div className="onboarding">
      <div className="onboarding__card">
        <div className="onboarding__mark-wrap">
          <img src="/nightverix-icon.png" alt="" className="onboarding__mark" />
        </div>
        <h1>Bienvenido a Nightverix Client</h1>
        <p className="onboarding__sub">
          Antes de arrancar, elegí cómo lo querés ver — se puede cambiar después desde Ajustes.
        </p>

        <div className="onboarding__field onboarding__field--theme">
          <span className="onboarding__field-label">Tema</span>
          <div className="settings__segmented" role="radiogroup" aria-label="Tema">
            {THEME_OPTIONS.map((option) => (
              <button
                key={option.value}
                type="button"
                role="radio"
                aria-checked={mode === option.value}
                data-active={mode === option.value}
                onClick={() => setMode(option.value)}
              >
                {option.label}
              </button>
            ))}
          </div>
        </div>

        <div className="onboarding__field onboarding__field--accent">
          <span className="onboarding__field-label">Color de acento</span>
          <div className="settings__swatches" role="radiogroup" aria-label="Color de acento">
            {ACCENT_PRESETS.map((preset) => (
              <button
                key={preset.hue}
                type="button"
                role="radio"
                aria-checked={accentHue === preset.hue}
                aria-label={preset.name}
                title={preset.name}
                data-active={accentHue === preset.hue}
                className="settings__swatch"
                style={{ ["--swatch-color" as string]: `hsl(${preset.hue} 100% 60%)` }}
                onClick={() => setAccentHue(preset.hue)}
              />
            ))}
          </div>
        </div>

        <div className="onboarding__field onboarding__field--legend">
          <span className="onboarding__field-label">Así se ven los elementos</span>
          <div className="onboarding__legend">
            <div className="onboarding__legend-item">
              <Button variant="primary" size="sm" tabIndex={-1}>
                Botón
              </Button>
              <span className="onboarding__legend-caption">Acción</span>
            </div>

            <div className="onboarding__legend-item">
              <div className="onboarding__legend-table">
                <span>Sodium</span>
                <span>1.2 MB</span>
              </div>
              <span className="onboarding__legend-caption">Tabla</span>
            </div>

            <div className="onboarding__legend-item">
              <div className="onboarding__legend-menu">
                <div>Renombrar</div>
                <div>Eliminar</div>
              </div>
              <span className="onboarding__legend-caption">Menú</span>
            </div>
          </div>
        </div>

        <Button variant="primary" size="lg" className="onboarding__continue" onClick={onDone}>
          Continuar
        </Button>
      </div>
    </div>
  );
}
