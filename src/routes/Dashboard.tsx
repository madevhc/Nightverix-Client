import { memo, useEffect, useMemo, useState } from "react";
import { invoke } from "@tauri-apps/api/core";
import { Link } from "react-router-dom";
import { Instance, PublicAccount, getActiveAccount, getSystemInfo, listInstances } from "../api";
import { PageScene } from "../components/PageScene";
import { PlayMenu } from "../components/PlayMenu";
import { Card } from "../components/ui/Card";
import { EmptyState } from "../components/ui/EmptyState";
import { SkinPreview } from "../components/SkinPreview";
import { CachedAvatar } from "../components/CachedAvatar";
import { LauncherNews } from "../components/LauncherServices";
import "./Dashboard.css";

export default function Dashboard() {
  const [account, setAccount] = useState<PublicAccount | null>(null);
  const [instances, setInstances] = useState<Instance[]>([]);
  const [appVersion, setAppVersion] = useState("0.1.0");

  useEffect(() => {
    let mounted = true;
    void Promise.all([
      getActiveAccount()
        .then(async (active) => {
          if (active) return active;
          const username = await invoke<string>("get_offline_username");
          return { id: "nightverix-local", username, mcUuid: "" } satisfies PublicAccount;
        })
        .catch(() => null),
      listInstances().catch(() => []),
      getSystemInfo().catch(() => null),
    ]).then(([active, savedInstances, system]) => {
      if (!mounted) return;
      setAccount(active);
      setInstances(savedInstances);
      if (system) setAppVersion(system.appVersion);
    });
    return () => {
      mounted = false;
    };
  }, []);

  const installedCount = useMemo(
    () => instances.reduce((count, instance) => count + Number(instance.installed), 0),
    [instances],
  );

  return (
    <PageScene className="page-scene--home">
      <div className="mainmenu__brand" aria-label="Nightverix Client">
        <img src="/nightverix-icon.png" alt="" className="mainmenu__logo" />
        <span>NIGHTVERIX</span>
      </div>

      <main className="mainmenu__dashboard">
        <Card className="mainmenu__launch" padding="lg">
          <Link
            to="/account"
            className="mainmenu__greeting"
            title="Gestionar cuentas y cambiar de usuario"
          >
            {account && account.id !== "nightverix-local" ? (
              <CachedAvatar username={account.username} className="mainmenu__greeting-avatar" />
            ) : (
              <span
                className="mainmenu__greeting-avatar mainmenu__greeting-avatar--empty"
                aria-hidden="true"
              />
            )}
            <span className="mainmenu__greeting-text">
              <small>
                {account?.id === "nightverix-local"
                  ? "Perfil local"
                  : account
                    ? "Sesión activa"
                    : "Sin sesión"}
              </small>
              <strong>{account?.username ?? "Invitado"}</strong>
            </span>
            <span className="mainmenu__account-action">
              Gestionar cuenta <ArrowIcon />
            </span>
          </Link>

          <div className="mainmenu__hero-copy">
            <span className="mainmenu__eyebrow">LISTO PARA JUGAR</span>
            <h1>
              Tu próxima partida
              <br />
              empieza aquí.
            </h1>
            <p>Elige una instancia, personaliza la experiencia y vuelve a tu mundo.</p>
          </div>
          <PlayMenu instances={instances} />
          <nav className="mainmenu__quick-links" aria-label="Accesos rápidos">
            <Link to="/library">
              <span className="mainmenu__quick-icon">
                <LibraryIcon />
              </span>
              <span>
                <strong>Biblioteca</strong>
                <small>{installedCount} instancias instaladas</small>
              </span>
              <ArrowIcon />
            </Link>
            <Link to="/mods">
              <span className="mainmenu__quick-icon">
                <ModsIcon />
              </span>
              <span>
                <strong>Explorar mods</strong>
                <small>Haz tuya cada partida</small>
              </span>
              <ArrowIcon />
            </Link>
          </nav>
        </Card>
        <ProfilePanel account={account} />
        <Card className="mainmenu__news" padding="md">
          <LauncherNews />
        </Card>
      </main>
      <footer className="statusbar">
        <span title="Versión Alpha de Nightverix Client">v{appVersion}</span>
      </footer>
    </PageScene>
  );
}

const ProfilePanel = memo(function ProfilePanel({ account }: { account: PublicAccount | null }) {
  return (
    <Card className="mainmenu__profile" padding="md">
      <div className="mainmenu__profile-heading">
        <span>TU PERFIL</span>
        <Link to="/account">
          Personalizar <ArrowIcon />
        </Link>
      </div>
      {account ? (
        <>
          <SkinPreview accountId={account.id} username={account.username} />
          <span className="mainmenu__skin-caption">
            Skin de <strong>{account.username}</strong> · arrastra para girar
          </span>
        </>
      ) : (
        <EmptyState
          icon={<UserIcon />}
          title="Sin sesión iniciada"
          description="Iniciá sesión para ver tu skin girando acá."
          action={
            <Link to="/account" className="btn btn--primary btn--sm">
              Iniciar sesión
            </Link>
          }
        />
      )}
    </Card>
  );
});

function ArrowIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M5 12h13M13 6l6 6-6 6"
        stroke="currentColor"
        strokeWidth="1.8"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}

function LibraryIcon() {
  return (
    <svg width="17" height="17" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="m12 4 7 4v8l-7 4-7-4V8l7-4Z"
        stroke="currentColor"
        strokeWidth="1.7"
        strokeLinejoin="round"
      />
      <path
        d="m5 8 7 4 7-4M12 12v8"
        stroke="currentColor"
        strokeWidth="1.7"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}

function ModsIcon() {
  return (
    <svg width="17" height="17" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M5 7.5h5V5a2 2 0 1 1 4 0v2.5h5v5h-2.5a2 2 0 1 0 0 4H19v2.5H14V17a2 2 0 1 0-4 0v2.5H5v-5h2.5a2 2 0 1 0 0-4H5v-3Z"
        stroke="currentColor"
        strokeWidth="1.65"
        strokeLinejoin="round"
      />
    </svg>
  );
}

function UserIcon() {
  return (
    <svg width="24" height="24" viewBox="0 0 24 24" fill="none">
      <circle cx="12" cy="8.2" r="3.4" stroke="currentColor" strokeWidth="1.6" />
      <path
        d="M5 19.5c0-3.3 3.13-6 7-6s7 2.7 7 6"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinecap="round"
      />
    </svg>
  );
}
