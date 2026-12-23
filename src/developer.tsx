import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { DeveloperWindow } from "./windows/DeveloperWindow";
import "./styles/global.css";

createRoot(document.getElementById("root") as HTMLElement).render(
  <StrictMode>
    <DeveloperWindow />
  </StrictMode>,
);
