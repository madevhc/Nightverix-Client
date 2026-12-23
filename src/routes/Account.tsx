import { useEffect, useRef, useState } from "react";
import { writeText } from "@tauri-apps/plugin-clipboard-manager";
import { Button } from "../components/ui/Button";
import { Card } from "../components/ui/Card";
import { SkinPreview } from "../components/SkinPreview";
import { CachedAvatar } from "../components/CachedAvatar";
import { PageScene, PageHeader } from "../components/PageScene";
import {
  DeviceCodeInfo,
  PublicAccount,
  getActiveAccount,
  listAccounts,
  logoutAccount,
  openInBrowser,
  pollDeviceLogin,
  removeAccount as removeAccountApi,
  setActiveAccount,
  startDeviceLogin,
} from "../api";
import "./Account.css";
import { AccountRow } from "../components/account/AccountRow";
import { SkinManager } from "../components/account/SkinManager";
import { SkinLibrary } from "../components/account/SkinLibrary";
import { MicrosoftIcon, CopyIcon, PrivacyIndicator } from "../components/account/AccountIcons";
import { OfflineProfile } from "../components/account/OfflineProfile";

type LoginStage = "idle" | "device-code" | "verifying";

export default function Account() {
  const [accounts, setAccounts] = useState<PublicAccount[]>([]);
  const [active, setActive] = useState<PublicAccount | null>(null);
  const [loaded, setLoaded] = useState(false);
  const [section, setSection] = useState<"appearance" | "accounts" | "local">("appearance");

  const [stage, setStage] = useState<LoginStage>("idle");
  const [deviceInfo, setDeviceInfo] = useState<DeviceCodeInfo | null>(null);
  const [loginError, setLoginError] = useState<string | null>(null);

  const pollRef = useRef<ReturnType<typeof setInterval> | null>(null);
  const expiryRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const [skinRefreshSignal, setSkinRefreshSignal] = useState(0);

  async function refresh() {
    const [list, activeAcc] = await Promise.all([listAccounts(), getActiveAccount()]);
    setAccounts(list);
    setActive(activeAcc);
    setLoaded(true);
  }

  useEffect(() => {
    refresh();
    return () => {
      if (pollRef.current) clearInterval(pollRef.current);
      if (expiryRef.current) clearTimeout(expiryRef.current);
    };
  }, []);

  function stopPolling() {
    if (pollRef.current) clearInterval(pollRef.current);
    if (expiryRef.current) clearTimeout(expiryRef.current);
    pollRef.current = null;
    expiryRef.current = null;
  }

  async function startLogin() {
    setLoginError(null);
    try {
      const info = await startDeviceLogin();
      setDeviceInfo(info);
      setStage("device-code");

      void openInBrowser(info.verificationUriComplete ?? info.verificationUri);

      pollRef.current = setInterval(async () => {
        try {
          const result = await pollDeviceLogin(info.deviceCode);
          if (result.status === "pending") return;

          stopPolling();
          if (result.status === "success") {
            setStage("verifying");
            await refresh();
            setStage("idle");
          } else {
            setLoginError(result.message);
            setStage("idle");
          }
        } catch (err) {
          stopPolling();
          setLoginError(String(err));
          setStage("idle");
        }
      }, info.interval * 1000);

      expiryRef.current = setTimeout(() => {
        stopPolling();
        setLoginError("El código ha caducado. Inténtalo de nuevo.");
        setStage("idle");
      }, info.expiresIn * 1000);
    } catch (err) {
      setLoginError(String(err));
      setStage("idle");
    }
  }

  function cancelLogin() {
    stopPolling();
    setStage("idle");
  }

  async function handleLogout() {
    await logoutAccount();
    await refresh();
  }

  async function handleUse(id: string) {
    await setActiveAccount(id);
    await refresh();
  }

  async function handleRemove(id: string) {
    await removeAccountApi(id);
    await refresh();
  }

  if (!loaded) return null;

  if (stage !== "idle") {
    return (
      <PageScene>
        <div className="account account--centered">
          <Card className="login-flow" padding="xl">
            <div className="login-flow__icon">
              <MicrosoftIcon />
            </div>

            {stage === "device-code" && deviceInfo && (
              <>
                <h1>Vincula tu cuenta de Microsoft</h1>
                <p className="login-flow__desc">
                  Ve a <strong>{deviceInfo.verificationUri.replace(/^https?:\/\//, "")}</strong>{" "}
                  desde cualquier dispositivo e introduce este código.
                </p>

                <div className="login-flow__code">
                  <span>{deviceInfo.userCode}</span>
                  <button
                    type="button"
                    className="login-flow__copy"
                    onClick={() => void writeText(deviceInfo.userCode)}
                    title="Copiar código"
                  >
                    <CopyIcon />
                  </button>
                </div>

                <div className="login-flow__actions">
                  <Button variant="ghost" onClick={cancelLogin}>
                    Cancelar
                  </Button>
                  <Button
                    variant="secondary"
                    onClick={() =>
                      void openInBrowser(
                        deviceInfo.verificationUriComplete ?? deviceInfo.verificationUri,
                      )
                    }
                  >
                    Abrir de nuevo
                  </Button>
                </div>

                <p className="login-flow__hint">Esperando confirmación en Microsoft…</p>
              </>
            )}

            {stage === "verifying" && (
              <>
                <div className="login-flow__spinner" />
                <h1>Verificando tu cuenta…</h1>
                <p className="login-flow__desc">Cargando tu perfil y tu skin de Minecraft.</p>
              </>
            )}
          </Card>
        </div>
      </PageScene>
    );
  }

  if (accounts.length === 0) {
    return (
      <PageScene>
        <div className="account account--welcome">
          <header className="account-studio__header">
            <div>
              <span className="account-studio__eyebrow">TU ESPACIO EN NIGHTVERIX</span>
              <h1>Tu perfil</h1>
              <p>Elige cómo quieres entrar a tu próxima partida.</p>
            </div>
          </header>
          <OfflineProfile />
          <Card className="account-hero" padding="xl">
            <div className="account-hero__icon">
              <MicrosoftIcon />
            </div>
            <h1>Inicia sesión</h1>
            <p>
              Conecta tu cuenta de Microsoft para jugar en servidores online, mostrar tu skin real y
              sincronizar tu perfil con Nightverix Client.
            </p>
            <Button variant="primary" size="md" onClick={startLogin} icon={<MicrosoftIcon small />}>
              Iniciar sesión con Microsoft
            </Button>
            <p className="account-hero__hint">
              Necesitas una cuenta de Minecraft: Java Edition vinculada a Microsoft.
            </p>
            {loginError && <p className="account-hero__error">{loginError}</p>}
          </Card>
        </div>
      </PageScene>
    );
  }

  if (!active) {
    return (
      <PageScene>
        <div className="account">
          <PageHeader
            eyebrow="Cuenta"
            title="Elige una cuenta"
            subtitle="Elige una cuenta para continuar."
            actions={
              <Button variant="secondary" onClick={startLogin}>
                + Añadir cuenta
              </Button>
            }
          />

          {loginError && <p className="account-hero__error">{loginError}</p>}

          <OfflineProfile />
          <div className="account-switcher account-switcher--standalone">
            {accounts.map((acc) => (
              <AccountRow
                key={acc.id}
                account={acc}
                isActive={false}
                onUse={() => handleUse(acc.id)}
                onRemove={() => handleRemove(acc.id)}
              />
            ))}
          </div>
        </div>
      </PageScene>
    );
  }

  return (
    <PageScene>
      <div className="account account--studio">
        <header className="account-studio__header">
          <div>
            <span className="account-studio__eyebrow">TU ESPACIO EN NIGHTVERIX</span>
            <h1>Tu perfil</h1>
            <p>Tu identidad, tus cuentas y tu estilo de juego.</p>
          </div>
          <Button variant="secondary" size="sm" onClick={startLogin}>
            + Añadir cuenta
          </Button>
        </header>
        {loginError && (
          <p className="account-hero__error" role="alert">
            {loginError}
          </p>
        )}
        <div className="account-studio__layout">
          <Card className="profile-card profile-card--studio" padding="lg">
            <span className="profile-card__badge">
              <span className="profile-card__dot" /> Cuenta activa
            </span>
            <div className="profile-card__identity">
              <CachedAvatar username={active.username} className="profile-card__avatar" />
              <div>
                <h2>{active.username}</h2>
                <span>Microsoft · Java Edition</span>
              </div>
            </div>
            <div className="profile-card__stage">
              <SkinPreview
                key={`${active.id}:${skinRefreshSignal}`}
                accountId={active.id}
                username={active.username}
              />
            </div>
            <p className="profile-card__rotate-hint">Arrastra para girar tu personaje</p>
            <button
              type="button"
              className="profile-card__uuid"
              onClick={() => void writeText(active.mcUuid)}
              title="Copiar UUID"
              aria-label="Copiar UUID de la cuenta"
            >
              <span className="profile-card__uuid-value">{active.mcUuid}</span>
              <PrivacyIndicator />
              <CopyIcon />
            </button>
            <div className="profile-card__actions">
              <Button variant="secondary" size="sm" onClick={() => setSection("accounts")}>
                Cambiar cuenta
              </Button>
              <Button variant="ghost" size="sm" onClick={handleLogout}>
                Cerrar sesión
              </Button>
            </div>
          </Card>
          <div className="account-studio__workspace">
            <nav className="account-studio__tabs" aria-label="Secciones de perfil">
              {(
                [
                  ["appearance", "✦", "Apariencia"],
                  ["accounts", "♙", `Cuentas (${accounts.length})`],
                  ["local", "⌂", "Perfil local"],
                ] as const
              ).map(([id, icon, label]) => (
                <button
                  type="button"
                  key={id}
                  aria-current={section === id ? "page" : undefined}
                  aria-controls="account-section"
                  onClick={() => setSection(id)}
                >
                  <span aria-hidden="true">{icon}</span>
                  {label}
                </button>
              ))}
            </nav>
            <section
              id="account-section"
              className="account-studio__section"
              aria-label={
                section === "appearance"
                  ? "Apariencia"
                  : section === "accounts"
                    ? "Cuentas guardadas"
                    : "Perfil local"
              }
            >
              {section === "appearance" && (
                <>
                  <div className="account-studio__intro">
                    <h2>Hazlo tuyo</h2>
                    <p>Elige tu modelo, cambia tu skin y guarda tus favoritas.</p>
                  </div>
                  <SkinManager
                    account={active}
                    refreshSignal={skinRefreshSignal}
                    onChanged={() => setSkinRefreshSignal((n) => n + 1)}
                  />
                  <SkinLibrary account={active} onWorn={() => setSkinRefreshSignal((n) => n + 1)} />
                </>
              )}
              {section === "accounts" && (
                <>
                  <div className="account-studio__intro">
                    <h2>Tus cuentas de Minecraft</h2>
                    <p>Selecciona la cuenta que quieres usar en tu próxima partida.</p>
                  </div>
                  <div className="account-switcher__list">
                    {accounts.map((acc) => (
                      <AccountRow
                        key={acc.id}
                        account={acc}
                        isActive={acc.id === active.id}
                        onUse={() => handleUse(acc.id)}
                        onRemove={() => handleRemove(acc.id)}
                      />
                    ))}
                  </div>
                </>
              )}
              {section === "local" && <OfflineProfile microsoftActive onSwitch={handleLogout} />}
            </section>
          </div>
        </div>
      </div>
    </PageScene>
  );
}
