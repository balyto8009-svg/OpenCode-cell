import { useLiveQuery } from "dexie-react-hooks";
import { useMemo, useState } from "react";
import type { Package, PackageStatus, Recipient, TrackingEvent, TrackingEventType } from "@agencia/shared";
import { db, logChange } from "../db";
import {
  formatDate,
  formatDateTime,
  formatWeight,
  packageStatusLabel,
  packageStatusTone,
  trackingTypeLabel,
} from "../lib/format";

const STATUS_OPTIONS: Array<{ value: PackageStatus | "all"; label: string }> = [
  { value: "all", label: "Todos" },
  { value: "received", label: "Recibidos" },
  { value: "bagged", label: "En bulto" },
  { value: "shipped", label: "Enviados" },
  { value: "arrived", label: "Llegaron" },
  { value: "out_for_delivery", label: "En reparto" },
  { value: "delivered", label: "Entregados" },
  { value: "cancelled", label: "Cancelados" },
];

const TRACKING_TYPES: TrackingEventType[] = [
  "creacion",
  "recibido",
  "consolidado",
  "en_transito",
  "llegada_cuba",
  "en_reparto",
  "entregado",
  "incidencia",
];

interface Props {
  onNewReception: () => void;
}

export function Packages({ onNewReception }: Props) {
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState<PackageStatus | "all">("all");
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [eventType, setEventType] = useState<TrackingEventType>("recibido");
  const [eventLocation, setEventLocation] = useState("");
  const [eventDescription, setEventDescription] = useState("");
  const [savingEvent, setSavingEvent] = useState(false);

  const rows = useLiveQuery(async () => {
    const packages = await db.packages.orderBy("received_at").reverse().toArray();
    const recipients = await db.recipients.bulkGet([...new Set(packages.map((p) => p.recipient_id))]);
    const map = new Map<string, Recipient>();
    for (const recipient of recipients) {
      if (recipient) map.set(recipient.id, recipient);
    }
    return packages.map((p) => ({ ...p, recipient: map.get(p.recipient_id) ?? null }));
  }, []);

  const selected = useMemo(() => (rows ?? []).find((r) => r.id === selectedId) ?? null, [rows, selectedId]);

  const events = useLiveQuery(async () => {
    if (!selectedId) return [];
    const list = await db.trackingEvents.where("package_id").equals(selectedId).toArray();
    return list
      .filter((e) => !e.deleted_at)
      .sort((a, b) => Date.parse(b.occurred_at) - Date.parse(a.occurred_at));
  }, [selectedId]);

  const filtered = useMemo(() => {
    if (!rows) return [];
    const term = query.trim().toLowerCase();
    return rows.filter((row) => {
      if (status !== "all" && row.status !== status) return false;
      if (!term) return true;
      const name = `${row.recipient?.first_name ?? ""} ${row.recipient?.last_name ?? ""} ${row.recipient?.second_last_name ?? ""}`.toLowerCase();
      return row.code.toLowerCase().includes(term) || name.includes(term) || (row.recipient?.identity_card ?? "").toLowerCase().includes(term);
    });
  }, [rows, query, status]);

  async function changePackageStatus(pkg: Package, next: PackageStatus) {
    const now = new Date().toISOString();
    const patch: Partial<Package> = { status: next, updated_at: now };
    if (next === "shipped") patch.shipped_at = now;
    if (next === "delivered") patch.delivered_at = now;
    const updated: Package = { ...pkg, ...patch };
    await db.packages.put(updated);
    await logChange("packages", pkg.id, "update", updated, now);
  }

  async function addEvent() {
    if (!selected) return;
    setSavingEvent(true);
    try {
      const now = new Date().toISOString();
      const event: TrackingEvent = {
        id: crypto.randomUUID(),
        package_id: selected.id,
        type: eventType,
        description: eventDescription.trim() || null,
        location: eventLocation.trim() || null,
        latitude: null,
        longitude: null,
        photo_path: null,
        created_by: null,
        occurred_at: now,
        created_at: now,
        updated_at: now,
        deleted_at: null,
      };
      await db.trackingEvents.add(event);
      await logChange("tracking_events", event.id, "insert", event, now);
      setEventDescription("");
      setEventLocation("");
    } finally {
      setSavingEvent(false);
    }
  }

  return (
    <div className="stack">
      <section className="hero compact">
        <div>
          <p className="eyebrow">Sede Miami</p>
          <h1>Paquetes</h1>
          <p className="muted">Consulta el estado de cada paquete y su historial de tracking.</p>
        </div>
        <button className="btn btn-primary" onClick={onNewReception}>+ Nueva recepción</button>
      </section>

      <section className="card">
        <div className="toolbar">
          <input
            className="search"
            placeholder="Buscar por código, nombre o carné…"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
          <select value={status} onChange={(e) => setStatus(e.target.value as PackageStatus | "all")}>
            {STATUS_OPTIONS.map((option) => (
              <option key={option.value} value={option.value}>{option.label}</option>
            ))}
          </select>
          <span className="muted small">{filtered.length} resultado(s)</span>
        </div>

        {rows === undefined ? (
          <p className="muted">Cargando…</p>
        ) : filtered.length === 0 ? (
          <div className="empty">
            <p>No hay paquetes que coincidan con el filtro.</p>
            <button className="btn btn-primary" onClick={onNewReception}>Registrar recepción</button>
          </div>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Código</th>
                  <th>Destinatario</th>
                  <th>Dirección</th>
                  <th>Peso</th>
                  <th>Envío</th>
                  <th>Entrega</th>
                  <th>Estado</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((row) => (
                  <tr key={row.id} onClick={() => setSelectedId(row.id)} style={{ cursor: "pointer", background: selectedId === row.id ? "rgba(15,118,110,0.06)" : undefined }}>
                    <td><span className="code">{row.code}</span></td>
                    <td>
                      <strong>{row.recipient ? `${row.recipient.first_name} ${row.recipient.last_name}` : "—"}</strong>
                      <div className="muted small">{row.recipient?.phone_primary ?? ""}</div>
                    </td>
                    <td>
                      {row.recipient?.reparto ?? row.recipient?.municipality ?? "—"}
                      <div className="muted small">{row.recipient?.address_line ?? ""}</div>
                    </td>
                    <td>{formatWeight(row.total_weight_lb)}</td>
                    <td>{formatDate(row.expected_ship_date)}</td>
                    <td>{formatDate(row.expected_delivery_date)}</td>
                    <td><span className={`badge ${packageStatusTone(row.status)}`}>{packageStatusLabel(row.status)}</span></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {selected ? (
        <div className="settings-grid">
          <section className="card">
            <h2>Detalle del paquete</h2>
            <div className="summary-row"><span>Código</span><strong>{selected.code}</strong></div>
            <div className="summary-row"><span>Destinatario</span><strong>{selected.recipient ? `${selected.recipient.first_name} ${selected.recipient.last_name}` : "—"}</strong></div>
            <div className="summary-row"><span>Teléfono</span><strong>{selected.recipient?.phone_primary ?? "—"}</strong></div>
            <div className="summary-row"><span>Dirección</span><strong>{selected.recipient?.address_line ?? "—"}</strong></div>
            <div className="summary-row"><span>Peso</span><strong>{formatWeight(selected.total_weight_lb)}</strong></div>
            <label className="field" style={{ marginTop: 12 }}>
              <span>Estado</span>
              <select value={selected.status} onChange={(e) => void changePackageStatus(selected, e.target.value as PackageStatus)}>
                {STATUS_OPTIONS.filter((o) => o.value !== "all").map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}
              </select>
            </label>
          </section>

          <section className="card">
            <h2>Tracking</h2>
            <div className="stack">
              <label className="field">
                <span>Evento</span>
                <select value={eventType} onChange={(e) => setEventType(e.target.value as TrackingEventType)}>
                  {TRACKING_TYPES.map((t) => <option key={t} value={t}>{trackingTypeLabel(t)}</option>)}
                </select>
              </label>
              <label className="field"><span>Ubicación</span><input value={eventLocation} onChange={(e) => setEventLocation(e.target.value)} placeholder="Miami / Holguín / ..." /></label>
              <label className="field"><span>Descripción</span><input value={eventDescription} onChange={(e) => setEventDescription(e.target.value)} placeholder="Detalle opcional" /></label>
              <button className="btn btn-primary" onClick={() => void addEvent()} disabled={savingEvent}>{savingEvent ? "Guardando…" : "Agregar evento"}</button>
            </div>

            <div style={{ marginTop: 16 }}>
              {(events ?? []).length === 0 ? (
                <p className="muted small">Sin eventos de tracking.</p>
              ) : (
                <div className="stack">
                  {(events ?? []).map((event) => (
                    <div key={event.id} className="card" style={{ padding: 12 }}>
                      <div className="row gap" style={{ justifyContent: "space-between" }}>
                        <strong>{trackingTypeLabel(event.type)}</strong>
                        <span className="muted small">{formatDateTime(event.occurred_at)}</span>
                      </div>
                      {event.location ? <div className="muted small">{event.location}</div> : null}
                      {event.description ? <div style={{ marginTop: 4 }}>{event.description}</div> : null}
                    </div>
                  ))}
                </div>
              )}
            </div>
          </section>
        </div>
      ) : null}
    </div>
  );
}
