import { useLiveQuery } from "dexie-react-hooks";
import { useState } from "react";
import type { Notification, NotificationType, StaffRole } from "@agencia/shared";
import { db, logChange } from "../db";
import { formatDateTime } from "../lib/format";

const TYPES: NotificationType[] = ["info", "success", "warning", "danger"];
const ROLES: StaffRole[] = ["admin", "supervisor", "empleado", "holguin", "mensajero", "cliente"];

export function Notifications() {
  const [title, setTitle] = useState("");
  const [message, setMessage] = useState("");
  const [type, setType] = useState<NotificationType>("info");
  const [role, setRole] = useState<StaffRole | "">("");
  const [url, setUrl] = useState("");
  const [saving, setSaving] = useState(false);

  const rows = useLiveQuery(async () => {
    const list = await db.notifications.orderBy("created_at").reverse().toArray();
    return list.filter((n) => !n.deleted_at);
  }, []);

  async function createNotification() {
    if (!title.trim() || !message.trim()) return;
    setSaving(true);
    try {
      const now = new Date().toISOString();
      const notification: Notification = {
        id: crypto.randomUUID(),
        staff_id: null,
        role: role || null,
        title: title.trim(),
        message: message.trim(),
        type,
        url: url.trim() || null,
        read_at: null,
        data: null,
        created_at: now,
        updated_at: now,
        deleted_at: null,
      };
      await db.notifications.add(notification);
      await logChange("notifications", notification.id, "insert", notification, now);
      setTitle("");
      setMessage("");
      setUrl("");
      setRole("");
      setType("info");
    } finally {
      setSaving(false);
    }
  }

  async function markRead(notification: Notification) {
    const now = new Date().toISOString();
    const updated: Notification = { ...notification, read_at: now, updated_at: now };
    await db.notifications.put(updated);
    await logChange("notifications", notification.id, "update", updated, now);
  }

  async function remove(notification: Notification) {
    const now = new Date().toISOString();
    const updated: Notification = { ...notification, deleted_at: now, updated_at: now };
    await db.notifications.put(updated);
    await logChange("notifications", notification.id, "delete", { id: notification.id, deleted_at: now, updated_at: now }, now);
  }

  const unread = (rows ?? []).filter((n) => !n.read_at).length;

  return (
    <div className="stack">
      <section className="hero compact">
        <div>
          <p className="eyebrow">Operaciones</p>
          <h1>Notificaciones</h1>
          <p className="muted">Avisos internos para el equipo. Se sincronizan cuando haya conexión.</p>
        </div>
        <span className="sync-chip"><span className="dot" />{unread} sin leer</span>
      </section>

      <div className="settings-grid">
        <section className="card">
          <h2>Nueva notificación</h2>
          <div className="stack">
            <label className="field"><span>Título</span><input value={title} onChange={(e) => setTitle(e.target.value)} placeholder="Paquete listo para reparto" /></label>
            <label className="field"><span>Mensaje</span><input value={message} onChange={(e) => setMessage(e.target.value)} placeholder="Detalle del aviso" /></label>
            <label className="field">
              <span>Tipo</span>
              <select value={type} onChange={(e) => setType(e.target.value as NotificationType)}>
                {TYPES.map((t) => <option key={t} value={t}>{t}</option>)}
              </select>
            </label>
            <label className="field">
              <span>Rol destino (opcional)</span>
              <select value={role} onChange={(e) => setRole(e.target.value as StaffRole | "")}>
                <option value="">Todos / sin rol</option>
                {ROLES.map((r) => <option key={r} value={r}>{r}</option>)}
              </select>
            </label>
            <label className="field"><span>URL interna (opcional)</span><input value={url} onChange={(e) => setUrl(e.target.value)} placeholder="/paquetes" /></label>
            <button className="btn btn-primary" onClick={() => void createNotification()} disabled={saving || !title.trim() || !message.trim()}>
              {saving ? "Guardando…" : "Crear notificación"}
            </button>
          </div>
        </section>

        <section className="card">
          <h2>Bandeja</h2>
          {rows === undefined ? <p className="muted">Cargando…</p> : rows.length === 0 ? <div className="empty"><p>No hay notificaciones.</p></div> : (
            <div className="stack">
              {rows.map((n) => (
                <div key={n.id} className="card" style={{ padding: 14, opacity: n.read_at ? 0.72 : 1 }}>
                  <div className="row gap" style={{ justifyContent: "space-between", alignItems: "flex-start" }}>
                    <div>
                      <strong>{n.title}</strong>
                      <div className="muted small">{formatDateTime(n.created_at)}{n.role ? ` · ${n.role}` : ""} · {n.type}</div>
                    </div>
                    {!n.read_at ? <span className="badge tone-blue">Nueva</span> : <span className="badge tone-gray">Leída</span>}
                  </div>
                  <p style={{ marginTop: 8 }}>{n.message}</p>
                  {n.url ? <div className="muted small">Destino: {n.url}</div> : null}
                  <div className="row gap" style={{ marginTop: 10 }}>
                    {!n.read_at ? <button className="btn" onClick={() => void markRead(n)}>Marcar leída</button> : null}
                    <button className="btn btn-ghost" onClick={() => void remove(n)}>Eliminar</button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
