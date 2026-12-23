import { PageScene } from "../components/PageScene";
import "./Credits.css";

const STACK: { name: string; role: string }[] = [
  { name: "Tauri", role: "Ventana y backend nativo" },
  { name: "Rust", role: "Login, descargas y lanzado del juego" },
  { name: "React", role: "Interfaz" },
  { name: "skinview3d", role: "Visor 3D de skins" },
  { name: "Discord Rich Presence", role: "Actividad en discord" },
];

const ALPHA_TESTERS: string[] = [
  "Maquinox",
  "Aika",
  "Lore",
  "ZZZ/Sara",
  "Kanade.",
  "RiceLeaf",
  "Cinn",
  "Oreganos",
  "Evample9122",
  "Jin",
  "Nemi",
  "qwelty",
  "1_D.A.R.M_6",
  "G1tchx",
  "Daniel Rozas",
];

export default function Credits() {
  return (
    <PageScene background="space">
      <div className="credits">
        <img src="/Nightverix_UI.png" alt="Nightverix Client" className="credits__logo" />

        <section className="credits__block">
          <span className="credits__label">Desarrollado por</span>
          <h2 className="credits__name credits__name--lead">MA_Dev</h2>
          <p className="credits__desc">
            Diseño, desarrollo y mantenimiento de Nightverix Client — el launcher y su mod para
            Fabric.
          </p>
        </section>

        <section className="credits__block">
          <span className="credits__label">Hecho con</span>
          <ul className="credits__stack">
            {STACK.map((item) => (
              <li key={item.name}>
                <span className="credits__stack-name">{item.name}</span>
                <span className="credits__stack-role">{item.role}</span>
              </li>
            ))}
          </ul>
        </section>

        {ALPHA_TESTERS.length > 0 && (
          <section className="credits__block">
            <span className="credits__label">Agradecimientos especiales</span>
            <p className="credits__thanks-sub">Alpha Testers</p>
            <div className="credits__names">
              {ALPHA_TESTERS.map((name) => (
                <span key={name} className="credits__name-chip">
                  {name}
                </span>
              ))}
            </div>
          </section>
        )}

        <p className="credits__disclaimer">
          Nightverix Client no es un producto oficial de Minecraft. No está aprobado por ni asociado
          con Mojang o Microsoft.
        </p>
      </div>
    </PageScene>
  );
}
