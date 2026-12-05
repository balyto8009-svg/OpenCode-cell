import { useLiveQuery } from "dexie-react-hooks";
import type { Recipient } from "@agencia/shared";
import { db } from "../db";
import { formatDate, formatWeight, packageStatusLabel, packageStatusTone } from "../lib/format";

interface Props {
  onNewReception: () => void;
  onOpenPackages: () => void;
}

export function Dashboard({ onNewReception, onOpenPackages }: Props) {
  const stats = useLiveQuery(async () => {
    const [customers, recipients, packages, delivered, bags, pending] = await Promise.all([
      db.customers.count(),
      db.recipients.count(),
      db.packages.count(),
      db.packages.where("status").equals("delivered").count(),
      db.bags.where("status").equals("open").count(),
      db.outbox.count(),
    ]);
    return { customers, recipients, packages, delivered, bags, pending };
  }, []);

  const recent = useLiveQuery(async () => {
    const packages = await db.packages.orderBy("received_at").reverse().limit(6).toArray();
    const recipients = await db.recipients.bulkGet([...new Set(packages.map((p) => p.recipient_id))]);
    const map = new Map<string, Recipient>();
    for (const recipient of recipients) {
      if (recipient) map.set(recipient.id, recipient);
    }
    return packages.map((p) => ({ ...p, recipient: map.get(p.recipient_id) ?? null }));
  }, []);

  return (
    <div className="stack">
      <section className="hero">
        <div>
          <p className="eyebrow">Sede Miami · Recepción y despacho</p>
          <h1>Control de envíos a Holguín</h1>
          <p className="muted">
            Registra clientes, destinatarios y paquetes. Todo se guarda en este equipo y se
            sincronizará con Supabase cuando haya conexión.
          </p>
        </div>
        <div className="hero-actions">
          <button className="btn btn-primary" onClick={onNewReception}>
            + Nueva recepción
          </button>
          <button className="btn" onClick={onOpenPackages}>
            Ver paquetes
          </button>
        </div>
      </section>

      <section className="stats">
        <Stat label="Clientes" value={stats?.customers ?? 0} hint="registrados" />
        <Stat label="Destinatarios" value={stats?.recipients ?? 0} hint="vinculados" />
        <Stat label="Paquetes" value={stats?.packages ?? 0} hint="en el sistema" />
        <Stat label="Entregados" value={stats?.delivered ?? 0} hint="con evidencia" tone="green" />
        <Stat label="Bultos abiertos" value={stats?.bags ?? 0} hint="listos para cargar" tone="blue" />
        <Stat label="Cambios pendientes" value={stats?.pending ?? 0} hint="por sincronizar" tone="amber" />
      </section>

      <section className="card">
        <div className="card-head">
          <div>
            <h2>Últimas recepciones</h2>
            <p className="muted small">Paquetes registrados recientemente en Miami.</p>
          </div>
          <button className="btn btn-ghost" onClick={onOpenPackages}>
            Ver todos
          </button>
        </div>

        {recent === undefined ? (
          <p className="muted">Cargando…</p>
        ) : recent.length === 0 ? (
          <div className="empty">
            <p>Todavía no hay paquetes registrados.</p>
            <button className="btn btn-primary" onClick={onNewReception}>
              Registrar el primero
            </button>
          </div>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Código</th>
                  <th>Destinatario</th>
                  <th>Reparto</th>
                  <th>Peso</th>
                  <th>Recibido</th>
                  <th>Estado</th>
                </tr>
              </thead>
              <tbody>
                {recent.map((p) => (
                  <tr key={p.id}>
                    <td><span className="code">{p.code}</span></td>
                    <td>
                      {p.recipient ? `${p.recipient.first_name} ${p.recipient.last_name}` : "—"}
                      <div className="muted small">{p.recipient?.municipality ?? ""}</div>
                    </td>
                    <td>{p.recipient?.reparto ?? "—"}</td>
                    <td>{formatWeight(p.total_weight_lb)}</td>
                    <td>{formatDate(p.received_at)}</td>
                    <td>
                      <span className={`badge ${packageStatusTone(p.status)}`}>
                        {packageStatusLabel(p.status)}
                      </span>
                    </td>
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

function Stat({
  label,
  value,
  hint,
  tone = "default",
}: {
  label: string;
  value: number;
  hint: string;
  tone?: "default" | "green" | "blue" | "amber";
}) {
  return (
    <div className={`stat stat-${tone}`}>
      <span className="stat-label">{label}</span>
      <strong className="stat-value">{value}</strong>
      <span className="stat-hint">{hint}</span>
    </div>
  );
}
