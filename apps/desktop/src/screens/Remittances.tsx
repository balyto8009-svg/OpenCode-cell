import { useLiveQuery } from "dexie-react-hooks";
import { useMemo, useState } from "react";
import {
  calculateRemittance,
  generateRemittanceCode,
  type DeliveryCurrency,
  type Remittance,
  type RemittanceStatus,
} from "@agencia/shared";
import { db, logChange } from "../db";
import { formatDateTime, formatMoney, remittanceStatusLabel, remittanceStatusTone } from "../lib/format";

const STATUS_OPTIONS: Array<{ value: RemittanceStatus | "all"; label: string }> = [
  { value: "all", label: "Todas" },
  { value: "requested", label: "Solicitadas" },
  { value: "paid", label: "Pagadas" },
  { value: "in_transit", label: "En tránsito" },
  { value: "out_for_delivery", label: "En reparto" },
  { value: "delivered", label: "Entregadas" },
  { value: "cancelled", label: "Canceladas" },
];

interface FormState {
  recipientId: string;
  amountUsd: string;
  feePercent: string;
  deliveryCurrency: DeliveryCurrency;
  exchangeRate: string;
  paymentMethod: string;
  paymentReference: string;
  notes: string;
}

const emptyForm: FormState = {
  recipientId: "",
  amountUsd: "",
  feePercent: "15",
  deliveryCurrency: "CUP",
  exchangeRate: "",
  paymentMethod: "",
  paymentReference: "",
  notes: "",
};

export function Remittances() {
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState<RemittanceStatus | "all">("all");
  const [form, setForm] = useState<FormState>(emptyForm);
  const [saving, setSaving] = useState(false);
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const recipients = useLiveQuery(async () => {
    const list = await db.recipients.orderBy("last_name").toArray();
    const customers = await db.customers.bulkGet([...new Set(list.map((r) => r.customer_id))]);
    const cmap = new Map(customers.filter(Boolean).map((c) => [c!.id, c!]));
    return list
      .filter((r) => !r.deleted_at)
      .map((r) => ({ ...r, customer: cmap.get(r.customer_id) ?? null }));
  }, []);

  const rows = useLiveQuery(async () => {
    const remittances = await db.remittances.orderBy("created_at").reverse().toArray();
    const recipientIds = [...new Set(remittances.map((r) => r.recipient_id))];
    const recs = await db.recipients.bulkGet(recipientIds);
    const recMap = new Map(recs.filter(Boolean).map((r) => [r!.id, r!]));
    const customerIds = [...new Set([...recMap.values()].map((r) => r.customer_id))];
    const customers = await db.customers.bulkGet(customerIds);
    const customerMap = new Map(customers.filter(Boolean).map((c) => [c!.id, c!]));
    return remittances
      .filter((r) => !r.deleted_at)
      .map((r) => {
        const recipient = recMap.get(r.recipient_id) ?? null;
        const customer = recipient ? customerMap.get(recipient.customer_id) ?? null : null;
        return { ...r, recipient, customer };
      });
  }, []);

  const latestRate = useLiveQuery(async () => {
    const rates = await db.exchangeRates.toArray();
    const active = rates.filter((r) => r.active && !r.deleted_at);
    active.sort((a, b) => Date.parse(b.effective_at) - Date.parse(a.effective_at));
    return active[0] ?? null;
  }, []);

  const quote = useMemo(() => {
    const amount = Number(form.amountUsd);
    const percent = Number(form.feePercent);
    const rate = form.exchangeRate.trim() ? Number(form.exchangeRate) : null;
    return calculateRemittance(
      Number.isFinite(amount) ? amount : 0,
      Number.isFinite(percent) ? percent : 15,
      rate !== null && Number.isFinite(rate) ? rate : null,
      form.deliveryCurrency,
    );
  }, [form.amountUsd, form.feePercent, form.exchangeRate, form.deliveryCurrency]);

  const filtered = useMemo(() => {
    if (!rows) return [];
    const term = query.trim().toLowerCase();
    return rows.filter((row) => {
      if (status !== "all" && row.status !== status) return false;
      if (!term) return true;
      const name = `${row.recipient?.first_name ?? ""} ${row.recipient?.last_name ?? ""} ${row.customer?.first_name ?? ""} ${row.customer?.last_name ?? ""}`.toLowerCase();
      return row.code.toLowerCase().includes(term) || name.includes(term);
    });
  }, [rows, query, status]);

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((prev) => ({ ...prev, [key]: value }));
  }

  async function createRemittance() {
    setSaving(true);
    setError(null);
    setMessage(null);
    try {
      const recipient = (recipients ?? []).find((r) => r.id === form.recipientId);
      if (!recipient) throw new Error("Selecciona un destinatario.");
      const amount = Number(form.amountUsd);
      if (!Number.isFinite(amount) || amount <= 0) throw new Error("El monto debe ser mayor que 0.");
      const percent = Number(form.feePercent);
      if (!Number.isFinite(percent) || percent < 0 || percent > 100) throw new Error("El porcentaje debe estar entre 0 y 100.");
      const rate = form.exchangeRate.trim() ? Number(form.exchangeRate) : null;
      if (form.deliveryCurrency !== "USD" && (rate === null || !Number.isFinite(rate) || rate <= 0)) {
        throw new Error("Indica una tasa de cambio válida para calcular la entrega.");
      }

      const q = calculateRemittance(amount, percent, rate, form.deliveryCurrency);
      const now = new Date().toISOString();
      const remittance: Remittance = {
        id: crypto.randomUUID(),
        code: generateRemittanceCode(),
        customer_id: recipient.customer_id,
        recipient_id: recipient.id,
        amount_usd: q.amountUsd,
        fee_percent: q.feePercent,
        fee_usd: q.feeUsd,
        total_usd: q.totalUsd,
        status: "requested",
        payment_method: form.paymentMethod.trim() || null,
        payment_reference: form.paymentReference.trim() || null,
        delivery_currency: q.deliveryCurrency,
        exchange_rate: q.exchangeRate,
        delivered_amount: q.deliveredAmount,
        requested_by: null,
        confirmed_by: null,
        delivered_by: null,
        confirmed_at: null,
        delivered_at: null,
        delivery_photo_path: null,
        notes: form.notes.trim() || null,
        created_at: now,
        updated_at: now,
        deleted_at: null,
      };

      await db.remittances.add(remittance);
      await logChange("remittances", remittance.id, "insert", remittance, now);
      setForm((prev) => ({ ...emptyForm, deliveryCurrency: prev.deliveryCurrency, exchangeRate: prev.exchangeRate, feePercent: prev.feePercent }));
      setMessage(`Remesa ${remittance.code} creada.`);
    } catch (e) {
      setError(e instanceof Error ? e.message : "No se pudo crear la remesa.");
    } finally {
      setSaving(false);
    }
  }

  async function markStatus(row: Remittance & { recipient?: unknown; customer?: unknown }, next: RemittanceStatus) {
    const now = new Date().toISOString();
    const { recipient: _r, customer: _c, ...base } = row as Remittance & { recipient?: unknown; customer?: unknown };
    const remittance = base as Remittance;
    const patch: Partial<Remittance> = { status: next, updated_at: now };
    if (next === "paid") patch.confirmed_at = now;
    if (next === "delivered") patch.delivered_at = now;
    const updated: Remittance = { ...remittance, ...patch };
    await db.remittances.put(updated);
    await logChange("remittances", remittance.id, "update", updated, now);
  }

  return (
    <div className="stack">
      <section className="hero compact">
        <div>
          <p className="eyebrow">Miami → Holguín</p>
          <h1>Remesas</h1>
          <p className="muted">Registra remesas, calcula el costo de envío y el monto a entregar.</p>
        </div>
      </section>

      {message ? <div className="alert success">{message}</div> : null}
      {error ? <div className="alert warn">{error}</div> : null}

      <div className="settings-grid">
        <section className="card">
          <h2>Nueva remesa</h2>
          <p className="muted small">
            Selecciona un destinatario existente. Si falta, créalo primero en Recepción.
          </p>
          <div className="stack">
            <label className="field">
              <span>Destinatario</span>
              <select value={form.recipientId} onChange={(e) => setField("recipientId", e.target.value)}>
                <option value="">Seleccionar…</option>
                {(recipients ?? []).map((r) => (
                  <option key={r.id} value={r.id}>
                    {r.first_name} {r.last_name} — {r.customer ? `${r.customer.first_name} ${r.customer.last_name}` : "cliente"}
                  </option>
                ))}
              </select>
            </label>
            <label className="field">
              <span>Monto (USD)</span>
              <input type="number" min="0" step="0.01" value={form.amountUsd} onChange={(e) => setField("amountUsd", e.target.value)} />
            </label>
            <label className="field">
              <span>Porcentaje de envío (%)</span>
              <input type="number" min="0" max="100" step="0.01" value={form.feePercent} onChange={(e) => setField("feePercent", e.target.value)} />
            </label>
            <label className="field">
              <span>Moneda de entrega</span>
              <select value={form.deliveryCurrency} onChange={(e) => setField("deliveryCurrency", e.target.value as DeliveryCurrency)}>
                <option value="CUP">CUP</option>
                <option value="USD">USD</option>
                <option value="MLC">MLC</option>
              </select>
            </label>
            <label className="field">
              <span>Tasa (CUP por 1 USD)</span>
              <input
                type="number"
                min="0"
                step="0.01"
                value={form.exchangeRate}
                onChange={(e) => setField("exchangeRate", e.target.value)}
                placeholder={latestRate ? String(latestRate.rate_cup_per_usd) : "Ej. 320"}
              />
            </label>
            <label className="field">
              <span>Método de pago</span>
              <input value={form.paymentMethod} onChange={(e) => setField("paymentMethod", e.target.value)} placeholder="Efectivo, Zelle, etc." />
            </label>
            <label className="field">
              <span>Referencia</span>
              <input value={form.paymentReference} onChange={(e) => setField("paymentReference", e.target.value)} />
            </label>
            <label className="field">
              <span>Notas</span>
              <input value={form.notes} onChange={(e) => setField("notes", e.target.value)} />
            </label>

            <div className="card" style={{ padding: 16 }}>
              <div className="summary-row"><span>Monto</span><strong>{formatMoney(quote.amountUsd)}</strong></div>
              <div className="summary-row"><span>Costo envío ({quote.feePercent}%)</span><strong>{formatMoney(quote.feeUsd)}</strong></div>
              <div className="summary-row"><span>Total a cobrar</span><strong>{formatMoney(quote.totalUsd)}</strong></div>
              <div className="summary-row">
                <span>A entregar</span>
                <strong>
                  {quote.deliveredAmount === null
                    ? "—"
                    : quote.deliveryCurrency === "USD"
                      ? formatMoney(quote.deliveredAmount)
                      : `${quote.deliveredAmount.toLocaleString("es-ES")} ${quote.deliveryCurrency}`}
                </strong>
              </div>
            </div>

            {quote.warnings.length > 0 ? (
              <div className="alert warn">{quote.warnings.join(" ")}</div>
            ) : null}

            <button className="btn btn-primary" onClick={createRemittance} disabled={saving}>
              {saving ? "Guardando…" : "Crear remesa"}
            </button>
          </div>
        </section>

        <section className="card">
          <h2>Remesas registradas</h2>
          <div className="toolbar">
            <input className="search" placeholder="Buscar por código o nombre…" value={query} onChange={(e) => setQuery(e.target.value)} />
            <select value={status} onChange={(e) => setStatus(e.target.value as RemittanceStatus | "all")}>
              {STATUS_OPTIONS.map((option) => (
                <option key={option.value} value={option.value}>{option.label}</option>
              ))}
            </select>
            <span className="muted small">{filtered.length} resultado(s)</span>
          </div>

          {rows === undefined ? (
            <p className="muted">Cargando…</p>
          ) : filtered.length === 0 ? (
            <div className="empty"><p>No hay remesas registradas.</p></div>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Código</th>
                    <th>Destinatario</th>
                    <th>Monto</th>
                    <th>Total</th>
                    <th>Entrega</th>
                    <th>Estado</th>
                    <th>Acción</th>
                  </tr>
                </thead>
                <tbody>
                  {filtered.map((row) => (
                    <tr key={row.id}>
                      <td>
                        <span className="code">{row.code}</span>
                        <div className="muted small">{formatDateTime(row.created_at)}</div>
                      </td>
                      <td>
                        <strong>{row.recipient ? `${row.recipient.first_name} ${row.recipient.last_name}` : "—"}</strong>
                        <div className="muted small">{row.customer ? `${row.customer.first_name} ${row.customer.last_name}` : ""}</div>
                      </td>
                      <td>{formatMoney(row.amount_usd)}</td>
                      <td>{formatMoney(row.total_usd)}</td>
                      <td>
                        {row.delivered_amount === null
                          ? "—"
                          : row.delivery_currency === "USD"
                            ? formatMoney(row.delivered_amount)
                            : `${row.delivered_amount.toLocaleString("es-ES")} ${row.delivery_currency}`}
                      </td>
                      <td><span className={`badge ${remittanceStatusTone(row.status)}`}>{remittanceStatusLabel(row.status)}</span></td>
                      <td>
                        <select
                          value={row.status}
                          onChange={(e) => void markStatus(row, e.target.value as RemittanceStatus)}
                        >
                          {STATUS_OPTIONS.filter((o) => o.value !== "all").map((o) => (
                            <option key={o.value} value={o.value}>{o.label}</option>
                          ))}
                        </select>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
