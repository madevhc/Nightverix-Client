import { NavLink } from "react-router-dom";
import { HeartIcon } from "../components/ui/HeartIcon";
import "./Sidebar.css";

const NAV_ITEMS = [
  { to: "/", label: "Inicio", icon: HomeIcon },
  { to: "/library", label: "Biblioteca", icon: LayersIcon },
  { to: "/instances", label: "Instancias", icon: GridIcon },
  { to: "/console", label: "Consola", icon: TerminalIcon },
  { to: "/mods", label: "Mods", icon: ModLibraryIcon },
  { to: "/friends", label: "Amigos", icon: FriendsIcon },
  { to: "/account", label: "Cuenta", icon: UserIcon },
  { to: "/credits", label: "Créditos", icon: SparkleIcon },
  { to: "/settings", label: "Ajustes", icon: GearIcon },
] as const;

export function Sidebar() {
  return (
    <nav className="sidebar" aria-label="Navegación principal">
      {NAV_ITEMS.map(({ to, label, icon: Icon }) => (
        <NavLink
          key={to}
          to={to}
          end={to === "/"}
          className="sidebar__link"
          aria-label={label}
          title={label}
        >
          <Icon />
        </NavLink>
      ))}
      <div className="sidebar__spacer" />
      <NavLink
        to="/support"
        className="sidebar__link sidebar__link--support"
        aria-label="Apoyar el proyecto"
        title="Apoyar el proyecto"
      >
        <HeartIcon />
      </NavLink>
    </nav>
  );
}

function HomeIcon() {
  return (
    <svg width="23" height="23" viewBox="0 0 24 24" fill="none">
      <path
        d="M4 11.5 12 4l8 7.5"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <path
        d="M6 10v8.5a1 1 0 0 0 1 1h10a1 1 0 0 0 1-1V10"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}

function LayersIcon() {
  return (
    <svg width="23" height="23" viewBox="0 0 24 24" fill="none">
      <path
        d="M12 4 4 8.5 12 13l8-4.5L12 4Z"
        stroke="currentColor"
        strokeWidth="1.5"
        strokeLinejoin="round"
      />
      <path
        d="M4 12.5 12 17l8-4.5"
        stroke="currentColor"
        strokeWidth="1.5"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <path
        d="M4 16.5 12 21l8-4.5"
        stroke="currentColor"
        strokeWidth="1.5"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}

function GridIcon() {
  return (
    <svg width="23" height="23" viewBox="0 0 24 24" fill="none">
      <rect x="4" y="4" width="7" height="7" rx="1.6" stroke="currentColor" strokeWidth="1.5" />
      <rect x="13" y="4" width="7" height="7" rx="1.6" stroke="currentColor" strokeWidth="1.5" />
      <rect x="4" y="13" width="7" height="7" rx="1.6" stroke="currentColor" strokeWidth="1.5" />
      <rect x="13" y="13" width="7" height="7" rx="1.6" stroke="currentColor" strokeWidth="1.5" />
    </svg>
  );
}

function ModLibraryIcon() {
  return (
    <svg width="23" height="23" viewBox="0 0 24 24" fill="none">
      <path
        d="m12 3.5 7 4v9l-7 4-7-4v-9l7-4Z"
        stroke="currentColor"
        strokeWidth="1.55"
        strokeLinejoin="round"
      />
      <path
        d="m5 7.5 7 4 7-4M12 11.5v9"
        stroke="currentColor"
        strokeWidth="1.55"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <path d="M9.6 15.25h4.8" stroke="currentColor" strokeWidth="1.55" strokeLinecap="round" />
    </svg>
  );
}

function UserIcon() {
  return (
    <svg width="23" height="23" viewBox="0 0 24 24" fill="none">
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

function TerminalIcon() {
  return (
    <svg width="23" height="23" viewBox="0 0 24 24" fill="none">
      <rect x="3" y="4" width="18" height="16" rx="2" stroke="currentColor" strokeWidth="1.6" />
      <path
        d="M7 9l3 3-3 3M12 15h5"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}

function SparkleIcon() {
  return (
    <svg width="23" height="23" viewBox="0 0 24 24" fill="none">
      <path
        d="M12 3.5 13.9 9l5.6 1.9-5.6 1.9L12 18.4 10.1 12.8 4.5 10.9l5.6-1.9L12 3.5Z"
        stroke="currentColor"
        strokeWidth="1.4"
        strokeLinejoin="round"
      />
      <path
        d="m18.5 15.5.6 1.7 1.7.6-1.7.6-.6 1.7-.6-1.7-1.7-.6 1.7-.6.6-1.7Z"
        stroke="currentColor"
        strokeWidth="1.1"
        strokeLinejoin="round"
      />
    </svg>
  );
}

function GearIcon() {
  return (
    <svg width="23" height="23" viewBox="0 0 24 24" fill="none">
      <path
        d="M10.02 3.75h3.96l.62 2.05c.45.18.88.42 1.26.7l2.03-.72 1.98 3.42-1.4 1.63c.04.24.06.48.06.73s-.02.49-.06.73l1.4 1.63-1.98 3.42-2.03-.72c-.38.28-.81.52-1.26.7l-.62 2.05h-3.96l-.62-2.05a6.1 6.1 0 0 1-1.26-.7l-2.03.72-1.98-3.42 1.4-1.63A5.67 5.67 0 0 1 5.47 12c0-.25.02-.49.06-.73l-1.4-1.63 1.98-3.42 2.03.72c.38-.28.81-.52 1.26-.7l.62-2.05Z"
        stroke="currentColor"
        strokeWidth="1.45"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <circle cx="12" cy="12" r="2.4" stroke="currentColor" strokeWidth="1.55" />
    </svg>
  );
}

function FriendsIcon() {
  return (
    <svg
      width="23"
      height="23"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.5"
      strokeLinecap="round"
    >
      <circle cx="9" cy="8" r="3" />
      <path d="M3 20v-2a6 6 0 0 1 12 0v2M16 5a3 3 0 0 1 0 6M18 14a5 5 0 0 1 3 4v2" />
    </svg>
  );
}
