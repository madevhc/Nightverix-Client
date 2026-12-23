import { useEffect, useState } from "react";
import "./SplashIntro.css";

type IntroPhase = "credit" | "reveal";

const CREDIT_DURATION_MS = 2200;
const REVEAL_DURATION_MS = 3800;

function seededRandom(seed: number): number {
  const x = Math.sin(seed) * 10000;
  return x - Math.floor(x);
}

const STARS = Array.from({ length: 55 }, (_, i) => ({
  left: `${(seededRandom(i * 12.9898) * 100).toFixed(2)}%`,
  top: `${(seededRandom(i * 78.233) * 100).toFixed(2)}%`,
  size: 1 + seededRandom(i * 37.719) * 2,
  delay: `${(seededRandom(i * 4.271) * 4).toFixed(2)}s`,
  duration: `${(2.4 + seededRandom(i * 91.345) * 2.6).toFixed(2)}s`,
}));

export function SplashIntro({ onFinished }: { onFinished: () => void }) {
  const [phase, setPhase] = useState<IntroPhase>("credit");

  useEffect(() => {
    const t = window.setTimeout(() => setPhase("reveal"), CREDIT_DURATION_MS);
    return () => window.clearTimeout(t);
  }, []);

  useEffect(() => {
    if (phase !== "reveal") return;
    const t = window.setTimeout(onFinished, REVEAL_DURATION_MS);
    return () => window.clearTimeout(t);
  }, [phase, onFinished]);

  return (
    <div className="splash">
      <div className="splash__stars">
        {STARS.map((s, i) => (
          <span
            key={i}
            className="splash__star"
            style={{
              left: s.left,
              top: s.top,
              width: s.size,
              height: s.size,
              animationDelay: s.delay,
              animationDuration: s.duration,
            }}
          />
        ))}
      </div>

      <div className="splash__moon" />
      {phase === "reveal" && <div className="splash__comet" />}

      {phase === "credit" && (
        <div className="splash__credit">
          <span className="splash__credit-label">Desarrollado por</span>
          <img src="/madev-logo.png" alt="MA_Dev" className="splash__credit-logo" />
        </div>
      )}

      {phase === "reveal" && (
        <div className="splash__logo-wrap">
          <div className="splash__flash" />
          <img src="/Nightverix_UI.png" alt="Nightverix Client" className="splash__logo" />
        </div>
      )}
    </div>
  );
}
