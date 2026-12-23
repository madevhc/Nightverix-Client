import { lazy, Suspense, useEffect } from "react";
import { Routes, Route, useNavigate } from "react-router-dom";
import { LauncherUpdate } from "../components/LauncherServices";
import { TitleBar } from "./TitleBar";
import { Sidebar } from "./Sidebar";
import { CommandPalette } from "../components/CommandPalette";
import { ConsolePanel } from "../components/ConsolePanel";
import { DeveloperShortcut } from "../components/DeveloperPanel";
import { getAppSettings, onAppSettingsChanged, onTrayNavigate } from "../api";
import Dashboard from "../routes/Dashboard";
import "./MainLayout.css";

const routeModules = {
  Library: () => import("../routes/Library"),
  Instances: () => import("../routes/Instances"),
  Console: () => import("../routes/Console"),
  Mods: () => import("../routes/Mods"),
  Friends: () => import("../routes/Friends"),
  Account: () => import("../routes/Account"),
  Credits: () => import("../routes/Credits"),
  Support: () => import("../routes/Support"),
  Settings: () => import("../routes/Settings"),
};

const Library = lazy(routeModules.Library);
const Instances = lazy(routeModules.Instances);
const Console = lazy(routeModules.Console);
const Mods = lazy(routeModules.Mods);
const Friends = lazy(routeModules.Friends);
const Account = lazy(routeModules.Account);
const Credits = lazy(routeModules.Credits);
const Support = lazy(routeModules.Support);
const Settings = lazy(routeModules.Settings);

function preloadRoutes() {
  for (const load of Object.values(routeModules)) void load().catch(() => {});
}

export default function MainLayout() {
  const navigate = useNavigate();
  useEffect(() => {
    const applyPrivacyMode = (enabled: boolean) => {
      document.documentElement.dataset.streamerMode = String(enabled);
    };
    getAppSettings()
      .then((settings) => applyPrivacyMode(settings.streamerMode))
      .catch(() => {});
    return onAppSettingsChanged((settings) => applyPrivacyMode(settings.streamerMode));
  }, []);

  useEffect(() => {
    const timer = window.setTimeout(preloadRoutes, 1200);
    return () => window.clearTimeout(timer);
  }, []);

  useEffect(() => {
    const unlisten = onTrayNavigate((route) => navigate(route));
    return () => {
      unlisten.then((stop) => stop());
    };
  }, [navigate]);

  return (
    <div className="main-layout">
      <TitleBar />
      <Sidebar />
      <LauncherUpdate />

      <main className="main-layout__content">
        <Suspense fallback={null}>
          <Routes>
            <Route path="/" element={<Dashboard />} />
            <Route path="/library" element={<Library />} />
            <Route path="/instances" element={<Instances />} />
            <Route path="/console" element={<Console />} />
            <Route path="/mods" element={<Mods />} />
            <Route path="/friends" element={<Friends />} />
            <Route path="/account" element={<Account />} />
            <Route path="/credits" element={<Credits />} />
            <Route path="/support" element={<Support />} />
            <Route path="/settings" element={<Settings />} />
          </Routes>
        </Suspense>
      </main>

      <CommandPalette />

      <DeveloperShortcut />

      <ConsolePanel />
    </div>
  );
}
