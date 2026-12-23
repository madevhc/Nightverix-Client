import { useEffect, useState } from "react";
import { BrowserRouter } from "react-router-dom";
import { ThemeProvider } from "./context/ThemeProvider";
import { RunningInstancesProvider } from "./context/RunningInstancesContext";
import { Onboarding } from "./components/onboarding/Onboarding";
import { ONBOARDING_STORAGE_KEY } from "./styles/tokens";
import { SocialProvider } from "./context/SocialContext";
import { DownloadProvider } from "./context/DownloadContext";
import MainLayout from "./layout/MainLayout";
import { onDeveloperResetOnboarding } from "./api";
import { dismissBootSplash } from "./lib/bootSplash";

function readOnboardingDone(): boolean {
  if (typeof window === "undefined") return true;
  return window.localStorage.getItem(ONBOARDING_STORAGE_KEY) === "true";
}

export default function App() {
  const [onboardingDone, setOnboardingDone] = useState(readOnboardingDone);

  function completeOnboarding() {
    window.localStorage.setItem(ONBOARDING_STORAGE_KEY, "true");
    setOnboardingDone(true);
  }

  useEffect(() => {
    const unlisten = onDeveloperResetOnboarding(() => {
      window.localStorage.removeItem(ONBOARDING_STORAGE_KEY);
      setOnboardingDone(false);
    });
    return () => {
      unlisten.then((callback) => callback());
    };
  }, []);

  useEffect(() => {
    const frame = window.requestAnimationFrame(() => dismissBootSplash());
    return () => window.cancelAnimationFrame(frame);
  }, []);

  return (
    <ThemeProvider>
      {onboardingDone ? (
        <RunningInstancesProvider>
          <DownloadProvider>
            <SocialProvider>
              <BrowserRouter>
                <MainLayout />
              </BrowserRouter>
            </SocialProvider>
          </DownloadProvider>
        </RunningInstancesProvider>
      ) : (
        <Onboarding onDone={completeOnboarding} />
      )}
    </ThemeProvider>
  );
}
