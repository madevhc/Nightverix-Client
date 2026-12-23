import { useNavigate } from "react-router-dom";
import { HeartIcon } from "../ui/HeartIcon";

export function AccountsClosedNotice() {
  const navigate = useNavigate();

  return (
    <section className="friends-closed glass-card">
      <span className="friends-closed__icon">
        <LockIcon />
      </span>
      <span className="friends-eyebrow">CUENTA NIGHTVERIX</span>
      <h2>Cerrado temporalmente</h2>
      <p>
        Ahora mismo no podemos enviar los correos de verificación y recuperación. Sin ellos no
        podemos proteger bien las cuentas, así que hemos cerrado el acceso y el registro por
        seguridad.
      </p>
      <p>
        Puedes seguir jugando con normalidad: tu cuenta de Microsoft, tu perfil local y tus
        instancias no se ven afectados.
      </p>
      <button
        type="button"
        className="friends-closed__support"
        onClick={() => navigate("/support")}
      >
        <HeartIcon size={18} />
        Apoyar el proyecto
      </button>
    </section>
  );
}

function LockIcon() {
  return (
    <svg width="28" height="28" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <rect
        x="5"
        y="10.5"
        width="14"
        height="9.5"
        rx="2.5"
        stroke="currentColor"
        strokeWidth="1.6"
      />
      <path d="M8 10.5V8a4 4 0 0 1 8 0v2.5" stroke="currentColor" strokeWidth="1.6" />
      <path d="M12 14.2v2.2" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" />
    </svg>
  );
}
