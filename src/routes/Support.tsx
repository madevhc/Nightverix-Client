import { useState, type ReactNode } from "react";
import { writeText } from "@tauri-apps/plugin-clipboard-manager";
import { openInBrowser } from "../api";
import { PageHeader, PageScene } from "../components/PageScene";
import { Button } from "../components/ui/Button";
import { HeartIcon } from "../components/ui/HeartIcon";
import { DONATION_LINKS } from "../lib/donations";
import { DISCORD_URL, NEW_ISSUE_URL, REPOSITORY_URL, WEBSITE_URL } from "../lib/links";
import "./Support.css";

export default function Support() {
  const [status, setStatus] = useState<string | null>(null);

  async function open(url: string) {
    setStatus(null);
    try {
      await openInBrowser(url);
    } catch {
      setStatus("No se pudo abrir el navegador.");
    }
  }

  async function share() {
    try {
      await writeText(WEBSITE_URL);
      setStatus("Enlace copiado. ¡Gracias por compartirlo!");
    } catch {
      setStatus(`No se pudo copiar el enlace: ${WEBSITE_URL}`);
    }
  }

  return (
    <PageScene>
      <PageHeader
        eyebrow="Apoyar"
        title="Apoya a Nightverix"
        subtitle="Pequeños gestos que ayudan mucho al proyecto."
      />
      <div className="support">
        <div className="support__actions">
          <SupportAction
            icon={<StarIcon />}
            title="Dar una estrella"
            description="Ayuda a que más gente descubra el proyecto en GitHub."
            onClick={() => void open(REPOSITORY_URL)}
          />
          <SupportAction
            icon={<BugIcon />}
            title="Reportar un fallo"
            description="Cuéntanos qué ha pasado y cómo repetirlo. Necesitas una cuenta de GitHub."
            onClick={() => void open(NEW_ISSUE_URL)}
          />
          <SupportAction
            icon={<ChatIcon />}
            title="Unirse al Discord"
            description="Comparte ideas, resuelve dudas y conoce a otros jugadores."
            onClick={() => void open(DISCORD_URL)}
          />
          <SupportAction
            icon={<ShareIcon />}
            title="Compartir el launcher"
            description="Copia el enlace de la web para enviárselo a tus amigos."
            onClick={() => void share()}
          />
        </div>
        <p className="support__status" role="status">
          {status}
        </p>
        <Donations onOpen={(url) => void open(url)} />
      </div>
    </PageScene>
  );
}

function SupportAction({
  icon,
  title,
  description,
  onClick,
}: {
  icon: ReactNode;
  title: string;
  description: string;
  onClick: () => void;
}) {
  return (
    <button type="button" className="support__action glass-card" onClick={onClick}>
      <span className="support__action-icon">{icon}</span>
      <span className="support__action-text">
        <strong>{title}</strong>
        <span>{description}</span>
      </span>
    </button>
  );
}

function Donations({ onOpen }: { onOpen: (url: string) => void }) {
  return (
    <section className="support__donations glass-card">
      <span className="support__heart">
        <HeartIcon size={26} />
      </span>
      <div>
        <h2>Donaciones</h2>
        <p>
          {DONATION_LINKS.length === 0 && "Muy pronto habrá un método para donar. "}
          Donar es opcional: no desbloquea funciones ni da ventajas dentro del juego.
        </p>
        {DONATION_LINKS.length > 0 && (
          <div className="support__links">
            {DONATION_LINKS.map((link) => (
              <Button key={link.url} variant="primary" onClick={() => onOpen(link.url)}>
                {link.label}
              </Button>
            ))}
          </div>
        )}
      </div>
    </section>
  );
}

function ActionIcon({ children }: { children: ReactNode }) {
  return (
    <svg
      width="22"
      height="22"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.6"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      {children}
    </svg>
  );
}

function StarIcon() {
  return (
    <ActionIcon>
      <path d="m12 4 2.5 5.1 5.6.8-4 4 .9 5.6-5-2.7-5 2.7.9-5.6-4-4 5.6-.8L12 4Z" />
    </ActionIcon>
  );
}

function BugIcon() {
  return (
    <ActionIcon>
      <rect x="8" y="8" width="8" height="11" rx="4" />
      <path d="M9.5 8a2.5 2.5 0 0 1 5 0M12 12v7M4 13h4m8 0h4M5 7l3 3m11-3-3 3M5 19l3-2.5m11 2.5-3-2.5" />
    </ActionIcon>
  );
}

function ChatIcon() {
  return (
    <ActionIcon>
      <path d="M5 5h14a1.5 1.5 0 0 1 1.5 1.5v8A1.5 1.5 0 0 1 19 16h-7l-4.5 3.5V16H5a1.5 1.5 0 0 1-1.5-1.5v-8A1.5 1.5 0 0 1 5 5Z" />
      <path d="M8 10.5h.01M12 10.5h.01M16 10.5h.01" />
    </ActionIcon>
  );
}

function ShareIcon() {
  return (
    <ActionIcon>
      <circle cx="6" cy="12" r="2.5" />
      <circle cx="17.5" cy="6" r="2.5" />
      <circle cx="17.5" cy="18" r="2.5" />
      <path d="m8.2 10.8 7-3.6m-7 6 7 3.6" />
    </ActionIcon>
  );
}
