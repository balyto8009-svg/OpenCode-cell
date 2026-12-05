import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { App } from "./App";
import { initDb } from "./db";
import "./styles.css";

void initDb().catch((error) => {
  console.error("No se pudo inicializar la base local", error);
});

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <App />
  </StrictMode>,
);
