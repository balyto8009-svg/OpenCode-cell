import { useState } from "react";
import { useLiveQuery } from "dexie-react-hooks";
import { db } from "./db";
import { Dashboard } from "./screens/Dashboard";
import { Reception } from "./screens/Reception";
import { Packages } from "./screens/Packages";
import { Bags } from "./screens/Bags";
import { Remittances } from "./screens/Remittances";
import { Combos } from "./screens/Combos";
import { Notifications } from "./screens/Notifications";
import { Reports } from "./screens/Reports";
import { Settings } from "./screens/Settings";

type Section = "dashboard" | "reception" | "packages" | "bags" | "remittances" | "combos" | "notifications" | "reports" | "settings";

const NAV: Array<{ id: Section; label: string; icon: IconName }> = [
  { id: "dashboard", label: "Inicio", icon: "home" },
  { id: "reception", label: "Recepción", icon: "plus" },
  { id: "packages", label: "Paquetes", icon: "box" },
  { id: "bags", label: "Bultos", icon: "bag" },
  { id: "remittances", label: "Remesas", icon: "money" },
  { id: "combos", label: "Combos", icon: "combo" },
  { id: "notifications", label: "Avisos", icon: "bell" },
  { id: "reports", label: "Reportes", icon: "chart" },
  { id: "settings", label: "Ajustes", icon: "settings" },
];

const TITLES: Record<Section, string> = {
  dashboard: "Panel de control",
  reception: "Nueva recepción",
  packages: "Paquetes",
  bags: "Bultos y maletines",
  remittances: "Remesas",
  combos: "Combos",
  notifications: "Notificaciones",
  reports: "Reportes",
  settings: "Configuración",
};

export function App() {
  const [section, setSection] = useState<Section>("dashboard");
  const pending = useLiveQuery(() => db.outbox.count(), []);
  const unreadNotifications = useLiveQuery(async () => {
    const list = await db.notifications.toArray();
    return list.filter((n) => !n.deleted_at && !n.read_at).length;
  }, []);

  return (
    <div className="app">
      <aside className="sidebar no-print">
        <div className="brand">
          <div className="brand-mark">📦</div>
          <div>
            <strong>Envíos Miami</strong>
            <span>Holguín · Cuba</span>
          </div>
        </div>

        <nav className="nav">
          {NAV.map((item) => (
            <button
              key={item.id}
              className={`nav-item ${section === item.id ? "active" : ""}`}
              onClick={() => setSection(item.id)}
            >
              <Icon name={item.icon} />
              <span>{item.label}</span>
              {item.id === "settings" && (pending ?? 0) > 0 ? (
                <em className="nav-badge">{pending}</em>
              ) : null}
              {item.id === "notifications" && (unreadNotifications ?? 0) > 0 ? (
                <em className="nav-badge">{unreadNotifications}</em>
              ) : null}
            </button>
          ))}
        </nav>

        <div className="sidebar-foot">
          <div className="offline-pill">
            <span className="dot" />
            Modo offline
          </div>
          <p className="muted small">Los datos se guardan en este equipo.</p>
        </div>
      </aside>

      <div className="main">
        <header className="topbar no-print">
          <div>
            <p className="eyebrow">Agencia de envíos</p>
            <h2>{TITLES[section]}</h2>
          </div>
          <div className="topbar-actions">
            <span className="sync-chip">
              <span className="dot" />
              {pending ?? 0} pendiente(s) de sincronizar
            </span>
            <button className="btn btn-primary" onClick={() => setSection("reception")}>
              + Recepción
            </button>
          </div>
        </header>

        <main className="content">
          {section === "dashboard" ? (
            <Dashboard
              onNewReception={() => setSection("reception")}
              onOpenPackages={() => setSection("packages")}
            />
          ) : null}
          {section === "reception" ? <Reception onDone={() => setSection("packages")} /> : null}
          {section === "packages" ? <Packages onNewReception={() => setSection("reception")} /> : null}
          {section === "bags" ? <Bags /> : null}
          {section === "remittances" ? <Remittances /> : null}
          {section === "combos" ? <Combos /> : null}
          {section === "notifications" ? <Notifications /> : null}
          {section === "reports" ? <Reports /> : null}
          {section === "settings" ? <Settings /> : null}
        </main>
      </div>
    </div>
  );
}

type IconName = "home" | "plus" | "box" | "bag" | "money" | "combo" | "bell" | "chart" | "settings";

function Icon({ name }: { name: IconName }) {
  const paths: Record<IconName, string> = {
    home: "M3 10.5 12 3l9 7.5M5 9.5V21h5v-6h4v6h5V9.5",
    plus: "M12 5v14M5 12h14",
    box: "M21 8.5 12 3 3 8.5v7L12 21l9-5.5v-7ZM3.5 8.7 12 13l8.5-4.3M12 13v8",
    bag: "M6 8h12l1 13H5L6 8Zm3 0V6a3 3 0 0 1 6 0v2",
    money: "M3 7h18v10H3V7Zm3 5a2 2 0 1 0 0-4v4Zm12 0v-4a2 2 0 0 0 0 4Zm-6 2a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5Z",
    combo: "M20 7 12 3 4 7v10l8 4 8-4V7Zm-8 11-5-2.5V9.7L12 12l5-2.3v5.8L12 18Zm0-8-5-2.5L12 5l5 2.5L12 10Z",
    bell: "M12 4a4 4 0 0 0-4 4v2.5L6 13v2h12v-2l-2-2.5V8a4 4 0 0 0-4-4Zm0 16a2.5 2.5 0 0 0 2.45-2h-4.9A2.5 2.5 0 0 0 12 20Z",
    chart: "M4 20h16M7 16V9m5 7V4m5 12v-7",
    settings: "M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6Zm7.4-3a7.4 7.4 0 0 0-.1-1l2-1.5-2-3.4-2.3 1a7.5 7.5 0 0 0-1.7-1L15 2h-4l-.4 2.6a7.5 7.5 0 0 0-1.7 1l-2.3-1-2 3.4 2 1.5a7.4 7.4 0 0 0 0 2l-2 1.5 2 3.4 2.3-1a7.5 7.5 0 0 0 1.7 1L11 22h4l.4-2.6a7.5 7.5 0 0 0 1.7-1l2.3 1 2-3.4-2-1.5c.1-.3.1-.7.1-1Z",
  };
  return (
    <svg className="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d={paths[name]} />
    </svg>
  );
}
