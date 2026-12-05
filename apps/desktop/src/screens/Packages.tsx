import { useLiveQuery } from "dexie-react-hooks";
import { useMemo, useState } from "react";
import type { PackageStatus, Recipient } from "@agencia/shared";
import { db } from "../db";
import { formatDate, formatWeight, packageStatusLabel, packageStatusTone } from "../lib/format";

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

interface Props {
  onNewReception: () => void;
}

export function Packages({ onNewReception }: Props) {
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState<PackageStatus | "all">("all");

  const rows = useLiveQuery(async () => {
    const packages = await db.packages.orderBy("received_at").reverse().toArray();
    const recipients = await db.recipients.bulkGet([...new Set(packages.map((p) => p.recipient_id))]);
    const map = new Map<string, Recipient>();
    for (const recipient of recipients) {
      if (recipient) map.set(recipient.id, recipient);
    }
    return packages.map((p) => ({ ...p, recipient: map.get(p.recipient_id) ?? null }));
  }, []);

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

  return (
    <div className="stack">
      <section className="hero compact">
        <div>
          <p className="eyebrow">Sede Miami</p>
          <h1>Paquetes</h1>
          <p className="muted">Consulta el estado de cada paquete y su destinatario.</p>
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
                  <tr key={row.id}>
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
    </div>
  );
}
