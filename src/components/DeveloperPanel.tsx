import { useEffect, useRef } from "react";
import { openDeveloperWindow, recordDeveloperClientLog } from "../api";

const ACTIVATION_WORD = "nightverix";

export function DeveloperShortcut() {
  const armedRef = useRef(false);
  const typedRef = useRef("");

  useEffect(() => {
    function onKeyDown(event: KeyboardEvent) {
      if (event.ctrlKey && event.shiftKey && event.key.toLowerCase() === "d") {
        event.preventDefault();
        armedRef.current = true;
        typedRef.current = "";
        return;
      }

      if (!armedRef.current) return;
      if (event.key === "Escape") {
        armedRef.current = false;
        typedRef.current = "";
        return;
      }
      if (event.key.length !== 1 || event.ctrlKey || event.metaKey || event.altKey) return;

      event.preventDefault();
      typedRef.current = `${typedRef.current}${event.key.toLowerCase()}`.slice(
        -ACTIVATION_WORD.length,
      );
      if (typedRef.current === ACTIVATION_WORD) {
        armedRef.current = false;
        typedRef.current = "";
        void openDeveloperWindow().catch(() => {});
      }
    }

    window.addEventListener("keydown", onKeyDown, true);
    return () => window.removeEventListener("keydown", onKeyDown, true);
  }, []);

  useEffect(() => {
    const describe = (value: unknown) =>
      value instanceof Error
        ? `${value.name}: ${value.message}\n${value.stack ?? ""}`
        : String(value);
    const onError = (event: ErrorEvent) => {
      void recordDeveloperClientLog("error", describe(event.error ?? event.message)).catch(
        () => {},
      );
    };
    const onRejection = (event: PromiseRejectionEvent) => {
      void recordDeveloperClientLog("error", `Promesa rechazada: ${describe(event.reason)}`).catch(
        () => {},
      );
    };
    const originalWarn = console.warn;
    const originalError = console.error;
    const captureWarn = (...values: unknown[]) => {
      void recordDeveloperClientLog("warn", values.map(describe).join(" ")).catch(() => {});
      originalWarn(...values);
    };
    const captureError = (...values: unknown[]) => {
      void recordDeveloperClientLog("error", values.map(describe).join(" ")).catch(() => {});
      originalError(...values);
    };
    console.warn = captureWarn;
    console.error = captureError;
    window.addEventListener("error", onError);
    window.addEventListener("unhandledrejection", onRejection);
    return () => {
      window.removeEventListener("error", onError);
      window.removeEventListener("unhandledrejection", onRejection);
      if (console.warn === captureWarn) console.warn = originalWarn;
      if (console.error === captureError) console.error = originalError;
    };
  }, []);

  return null;
}
