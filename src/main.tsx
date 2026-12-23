import { lazy, StrictMode, Suspense } from "react";
import { createRoot } from "react-dom/client";
import App from "./App";
import "./styles/global.css";

const CrashWindow = lazy(() =>
  import("./windows/CrashWindow").then((module) => ({ default: module.CrashWindow })),
);
const DeveloperWindow = lazy(() =>
  import("./windows/DeveloperWindow").then((module) => ({ default: module.DeveloperWindow })),
);

function currentWindowLabel(): string | undefined {
  try {
    const internals = (
      window as unknown as {
        __TAURI_INTERNALS__?: { metadata?: { currentWindow?: { label?: string } } };
      }
    ).__TAURI_INTERNALS__;
    return internals?.metadata?.currentWindow?.label;
  } catch {
    return undefined;
  }
}

const requestedWindow = new URLSearchParams(window.location.search).get("window");
const label = requestedWindow ?? currentWindowLabel();

const root =
  label === "crash" ? <CrashWindow /> : label === "developer" ? <DeveloperWindow /> : <App />;

createRoot(document.getElementById("root") as HTMLElement).render(
  <StrictMode>
    <Suspense fallback={null}>{root}</Suspense>
  </StrictMode>,
);
