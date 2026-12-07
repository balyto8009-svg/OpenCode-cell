import { useLiveQuery } from "dexie-react-hooks";
import { useMemo, useState } from "react";
import {
  generateComboOrderCode,
  type Combo,
  type ComboItem,
  type ComboOrder,
  type ComboOrderStatus,
  type ComboUnit,
} from "@agencia/shared";
import { db, logChange } from "../db";
import { comboOrderStatusLabel, comboOrderStatusTone, formatDateTime, formatMoney } from "../lib/format";

const STATUS_OPTIONS: Array<{ value: ComboOrderStatus | "all"; label: string }> = [
  { value: "all", label: "Todas" },
  { value: "requested", label: "Solicitadas" },
  { value: "confirmed", label: "Confirmadas" },
  { value: "purchasing", label: "Comprando" },
  { value: "purchased", label: "Compradas" },
  { value: "out_for_delivery", label: "En reparto" },
  { value: "delivered", label: "Entregadas" },
  { value: "cancelled", label: "Canceladas" },
];

const UNITS: ComboUnit[] = ["u", "lb", "kg", "oz", "l", "ml", "paquete"];

interface ItemDraft {
  name: string;
  quantity: string;
  unit: ComboUnit;
  note: string;
}

interface ComboForm {
  name: string;
  description: string;
  priceUsd: string;
  items: ItemDraft[];
}

interface OrderForm {
  comboId: string;
  recipientId: string;
  paymentMethod: string;
  paymentReference: string;
  notes: string;
}

const emptyItem = (): ItemDraft => ({ name: "", quantity: "1", unit: "u", note: "" });
const emptyComboForm: ComboForm = { name: "", description: "", priceUsd: "", items: [emptyItem()] };
const emptyOrderForm: OrderForm = { comboId: "", recipientId: "", paymentMethod: "", paymentReference: "", notes: "" };

export function Combos() {
  const [tab, setTab] = useState<"catalog" | "orders">("catalog");
  const [comboForm, setComboForm] = useState<ComboForm>(emptyComboForm);
  const [orderForm, setOrderForm] = useState<OrderForm>(emptyOrderForm);
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState<ComboOrderStatus | "all">("all");
  const [savingCombo, setSavingCombo] = useState(false);
  const [savingOrder, setSavingOrder] = useState(false);
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const combos = useLiveQuery(async () => {
    const list = await db.combos.orderBy("created_at").reverse().toArray();
    const items = await db.comboItems.toArray();
    const byCombo = new Map<string, ComboItem[]>();
    for (const item of items) {
      if (item.deleted_at) continue;
      const arr = byCombo.get(item.combo_id) ?? [];
      arr.push(item);
      byCombo.set(item.combo_id, arr);
    }
    return list.filter((c) => !c.deleted_at).map((c) => ({ ...c, items: byCombo.get(c.id) ?? [] }));
  }, []);

  const recipients = useLiveQuery(async () => {
    const list = await db.recipients.orderBy("last_name").toArray();
    const customers = await db.customers.bulkGet([...new Set(list.map((r) => r.customer_id))]);
    const cmap = new Map(customers.filter(Boolean).map((c) => [c!.id, c!]));
    return list.filter((r) => !r.deleted_at).map((r) => ({ ...r, customer: cmap.get(r.customer_id) ?? null }));
  }, []);

  const orders = useLiveQuery(async () => {
    const list = await db.comboOrders.orderBy("created_at").reverse().toArray();
    const comboIds = [...new Set(list.map((o) => o.combo_id))];
    const recIds = [...new Set(list.map((o) => o.recipient_id))];
    const [comboRows, recRows] = await Promise.all([db.combos.bulkGet(comboIds), db.recipients.bulkGet(recIds)]);
    const comboMap = new Map(comboRows.filter(Boolean).map((c) => [c!.id, c!]));
    const recMap = new Map(recRows.filter(Boolean).map((r) => [r!.id, r!]));
    const customerIds = [...new Set([...recMap.values()].map((r) => r.customer_id))];
    const customerRows = await db.customers.bulkGet(customerIds);
    const customerMap = new Map(customerRows.filter(Boolean).map((c) => [c!.id, c!]));
    return list.filter((o) => !o.deleted_at).map((o) => {
      const combo = comboMap.get(o.combo_id) ?? null;
      const recipient = recMap.get(o.recipient_id) ?? null;
      const customer = recipient ? customerMap.get(recipient.customer_id) ?? null : null;
      return { ...o, combo, recipient, customer };
    });
  }, []);

  const filteredOrders = useMemo(() => {
    if (!orders) return [];
    const term = query.trim().toLowerCase();
    return orders.filter((row) => {
      if (status !== "all" && row.status !== status) return false;
      if (!term) return true;
      const name = `${row.recipient?.first_name ?? ""} ${row.recipient?.last_name ?? ""} ${row.customer?.first_name ?? ""} ${row.customer?.last_name ?? ""} ${row.combo?.name ?? ""}`.toLowerCase();
      return row.code.toLowerCase().includes(term) || name.includes(term);
    });
  }, [orders, query, status]);

  function setItem(index: number, patch: Partial<ItemDraft>) {
    setComboForm((prev) => ({
      ...prev,
      items: prev.items.map((item, i) => (i === index ? { ...item, ...patch } : item)),
    }));
  }

  function addItem() {
    setComboForm((prev) => ({ ...prev, items: [...prev.items, emptyItem()] }));
  }

  function removeItem(index: number) {
    setComboForm((prev) => ({
      ...prev,
      items: prev.items.length === 1 ? prev.items : prev.items.filter((_, i) => i !== index),
    }));
  }

  async function createCombo() {
    setSavingCombo(true);
    setError(null);
    setMessage(null);
    try {
      const name = comboForm.name.trim();
      if (!name) throw new Error("El nombre del combo es obligatorio.");
      const price = Number(comboForm.priceUsd);
      if (!Number.isFinite(price) || price < 0) throw new Error("El precio debe ser mayor o igual a 0.");
      const items = comboForm.items
        .map((item) => ({
          name: item.name.trim(),
          quantity: Number(item.quantity),
          unit: item.unit,
          note: item.note.trim(),
        }))
        .filter((item) => item.name);
      if (items.length === 0) throw new Error("Agrega al menos un producto al combo.");
      for (const item of items) {
        if (!Number.isFinite(item.quantity) || item.quantity <= 0) throw new Error(`Cantidad inválida para "${item.name}".`);
      }

      const now = new Date().toISOString();
      const combo: Combo = {
        id: crypto.randomUUID(),
        name,
        description: comboForm.description.trim() || null,
        price_usd: price,
        photo_path: null,
        active: true,
        parent_combo_id: null,
        created_by: null,
        created_at: now,
        updated_at: now,
        deleted_at: null,
      };
      const comboItems: ComboItem[] = items.map((item) => ({
        id: crypto.randomUUID(),
        combo_id: combo.id,
        name: item.name,
        quantity: item.quantity,
        unit: item.unit,
        note: item.note || null,
        in_stock: false,
        purchased: false,
        purchase_price_usd: null,
        purchase_price_cup: null,
        purchased_by: null,
        purchased_at: null,
        created_at: now,
        updated_at: now,
        deleted_at: null,
      }));

      await db.transaction("rw", [db.combos, db.comboItems, db.outbox], async () => {
        await db.combos.add(combo);
        await db.comboItems.bulkAdd(comboItems);
        await logChange("combos", combo.id, "insert", combo, now);
        for (const item of comboItems) {
          await logChange("combo_items", item.id, "insert", item, now);
        }
      });

      setComboForm(emptyComboForm);
      setMessage(`Combo "${combo.name}" creado.`);
    } catch (e) {
      setError(e instanceof Error ? e.message : "No se pudo crear el combo.");
    } finally {
      setSavingCombo(false);
    }
  }

  async function createOrder() {
    setSavingOrder(true);
    setError(null);
    setMessage(null);
    try {
      const combo = (combos ?? []).find((c) => c.id === orderForm.comboId);
      if (!combo) throw new Error("Selecciona un combo.");
      const recipient = (recipients ?? []).find((r) => r.id === orderForm.recipientId);
      if (!recipient) throw new Error("Selecciona un destinatario.");

      const now = new Date().toISOString();
      const order: ComboOrder = {
        id: crypto.randomUUID(),
        code: generateComboOrderCode(),
        combo_id: combo.id,
        customer_id: recipient.customer_id,
        recipient_id: recipient.id,
        price_usd: combo.price_usd,
        status: "requested",
        purchase_cost_usd: 0,
        purchase_cost_cup: 0,
        purchase_note: orderForm.notes.trim() || null,
        payment_method: orderForm.paymentMethod.trim() || null,
        payment_reference: orderForm.paymentReference.trim() || null,
        requested_by: null,
        confirmed_by: null,
        purchased_by: null,
        delivered_by: null,
        confirmed_at: null,
        purchased_at: null,
        delivered_at: null,
        delivery_photo_path: null,
        partial_delivery_photo_path: null,
        delivery_note: null,
        is_custom: false,
        inherited_from_id: null,
        pending_products: [],
        created_at: now,
        updated_at: now,
        deleted_at: null,
      };

      await db.comboOrders.add(order);
      await logChange("combo_orders", order.id, "insert", order, now);
      setOrderForm((prev) => ({ ...emptyOrderForm, comboId: prev.comboId }));
      setMessage(`Orden ${order.code} creada.`);
    } catch (e) {
      setError(e instanceof Error ? e.message : "No se pudo crear la orden.");
    } finally {
      setSavingOrder(false);
    }
  }

  async function markOrderStatus(row: ComboOrder & { combo?: unknown; recipient?: unknown; customer?: unknown }, next: ComboOrderStatus) {
    const now = new Date().toISOString();
    const { combo: _combo, recipient: _r, customer: _c, ...base } = row as ComboOrder & { combo?: unknown; recipient?: unknown; customer?: unknown };
    const order = base as ComboOrder;
    const patch: Partial<ComboOrder> = { status: next, updated_at: now };
    if (next === "confirmed") patch.confirmed_at = now;
    if (next === "purchased") patch.purchased_at = now;
    if (next === "delivered") patch.delivered_at = now;
    const updated: ComboOrder = { ...order, ...patch };
    await db.comboOrders.put(updated);
    await logChange("combo_orders", order.id, "update", updated, now);
  }

  async function toggleComboActive(combo: Combo & { items?: unknown }) {
    const { items: _items, ...base } = combo as Combo & { items?: unknown };
    const clean = base as Combo;
    const now = new Date().toISOString();
    const updated: Combo = { ...clean, active: !clean.active, updated_at: now };
    await db.combos.put(updated);
    await logChange("combos", clean.id, "update", updated, now);
  }

  return (
    <div className="stack">
      <section className="hero compact">
        <div>
          <p className="eyebrow">Miami → Holguín</p>
          <h1>Combos</h1>
          <p className="muted">Crea combos de productos y registra órdenes para destinatarios.</p>
        </div>
        <div className="row gap">
          <button className={`btn ${tab === "catalog" ? "btn-primary" : ""}`} onClick={() => setTab("catalog")}>Catálogo</button>
          <button className={`btn ${tab === "orders" ? "btn-primary" : ""}`} onClick={() => setTab("orders")}>Órdenes</button>
        </div>
      </section>

      {message ? <div className="alert success">{message}</div> : null}
      {error ? <div className="alert warn">{error}</div> : null}

      {tab === "catalog" ? (
        <div className="settings-grid">
          <section className="card">
            <h2>Nuevo combo</h2>
            <div className="stack">
              <label className="field"><span>Nombre</span><input value={comboForm.name} onChange={(e) => setComboForm((p) => ({ ...p, name: e.target.value }))} placeholder="Combo familiar" /></label>
              <label className="field"><span>Precio (USD)</span><input type="number" min="0" step="0.01" value={comboForm.priceUsd} onChange={(e) => setComboForm((p) => ({ ...p, priceUsd: e.target.value }))} /></label>
              <label className="field"><span>Descripción</span><input value={comboForm.description} onChange={(e) => setComboForm((p) => ({ ...p, description: e.target.value }))} /></label>

              <div className="stack">
                <div className="row gap" style={{ justifyContent: "space-between", alignItems: "center" }}>
                  <strong>Productos</strong>
                  <button className="btn" type="button" onClick={addItem}>+ Producto</button>
                </div>
                {comboForm.items.map((item, index) => (
                  <div key={index} className="card" style={{ padding: 12 }}>
                    <div className="stack">
                      <label className="field"><span>Producto</span><input value={item.name} onChange={(e) => setItem(index, { name: e.target.value })} placeholder="Arroz" /></label>
                      <div className="row gap">
                        <label className="field" style={{ flex: 1 }}><span>Cantidad</span><input type="number" min="0" step="0.01" value={item.quantity} onChange={(e) => setItem(index, { quantity: e.target.value })} /></label>
                        <label className="field" style={{ flex: 1 }}>
                          <span>Unidad</span>
                          <select value={item.unit} onChange={(e) => setItem(index, { unit: e.target.value as ComboUnit })}>
                            {UNITS.map((u) => <option key={u} value={u}>{u}</option>)}
                          </select>
                        </label>
                      </div>
                      <label className="field"><span>Nota</span><input value={item.note} onChange={(e) => setItem(index, { note: e.target.value })} /></label>
                      {comboForm.items.length > 1 ? <button className="btn btn-ghost" type="button" onClick={() => removeItem(index)}>Quitar</button> : null}
                    </div>
                  </div>
                ))}
              </div>

              <button className="btn btn-primary" onClick={createCombo} disabled={savingCombo}>{savingCombo ? "Guardando…" : "Crear combo"}</button>
            </div>
          </section>

          <section className="card">
            <h2>Catálogo</h2>
            {combos === undefined ? <p className="muted">Cargando…</p> : combos.length === 0 ? <div className="empty"><p>No hay combos creados.</p></div> : (
              <div className="stack">
                {combos.map((combo) => (
                  <div key={combo.id} className="card" style={{ padding: 14 }}>
                    <div className="row gap" style={{ justifyContent: "space-between", alignItems: "flex-start" }}>
                      <div>
                        <strong>{combo.name}</strong>
                        <div className="muted small">{combo.description || "Sin descripción"}</div>
                        <div className="muted small">{combo.items.length} producto(s)</div>
                      </div>
                      <div style={{ textAlign: "right" }}>
                        <div><strong>{formatMoney(combo.price_usd)}</strong></div>
                        <span className={`badge ${combo.active ? "tone-green" : "tone-gray"}`}>{combo.active ? "Activo" : "Inactivo"}</span>
                      </div>
                    </div>
                    {combo.items.length > 0 ? (
                      <div className="muted small" style={{ marginTop: 8 }}>
                        {combo.items.map((i) => `${i.quantity} ${i.unit} ${i.name}`).join(" · ")}
                      </div>
                    ) : null}
                    <div style={{ marginTop: 10 }}>
                      <button className="btn" onClick={() => void toggleComboActive(combo)}>{combo.active ? "Desactivar" : "Activar"}</button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </section>
        </div>
      ) : (
        <div className="settings-grid">
          <section className="card">
            <h2>Nueva orden</h2>
            <p className="muted small">La orden usa el precio actual del combo y queda vinculada al destinatario.</p>
            <div className="stack">
              <label className="field">
                <span>Combo</span>
                <select value={orderForm.comboId} onChange={(e) => setOrderForm((p) => ({ ...p, comboId: e.target.value }))}>
                  <option value="">Seleccionar…</option>
                  {(combos ?? []).filter((c) => c.active).map((c) => <option key={c.id} value={c.id}>{c.name} — {formatMoney(c.price_usd)}</option>)}
                </select>
              </label>
              <label className="field">
                <span>Destinatario</span>
                <select value={orderForm.recipientId} onChange={(e) => setOrderForm((p) => ({ ...p, recipientId: e.target.value }))}>
                  <option value="">Seleccionar…</option>
                  {(recipients ?? []).map((r) => <option key={r.id} value={r.id}>{r.first_name} {r.last_name} — {r.customer ? `${r.customer.first_name} ${r.customer.last_name}` : "cliente"}</option>)}
                </select>
              </label>
              <label className="field"><span>Método de pago</span><input value={orderForm.paymentMethod} onChange={(e) => setOrderForm((p) => ({ ...p, paymentMethod: e.target.value }))} /></label>
              <label className="field"><span>Referencia</span><input value={orderForm.paymentReference} onChange={(e) => setOrderForm((p) => ({ ...p, paymentReference: e.target.value }))} /></label>
              <label className="field"><span>Nota</span><input value={orderForm.notes} onChange={(e) => setOrderForm((p) => ({ ...p, notes: e.target.value }))} /></label>
              <button className="btn btn-primary" onClick={createOrder} disabled={savingOrder}>{savingOrder ? "Guardando…" : "Crear orden"}</button>
            </div>
          </section>

          <section className="card">
            <h2>Órdenes</h2>
            <div className="toolbar">
              <input className="search" placeholder="Buscar por código, combo o nombre…" value={query} onChange={(e) => setQuery(e.target.value)} />
              <select value={status} onChange={(e) => setStatus(e.target.value as ComboOrderStatus | "all")}>
                {STATUS_OPTIONS.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
              </select>
              <span className="muted small">{filteredOrders.length} resultado(s)</span>
            </div>

            {orders === undefined ? <p className="muted">Cargando…</p> : filteredOrders.length === 0 ? <div className="empty"><p>No hay órdenes.</p></div> : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Código</th>
                      <th>Combo</th>
                      <th>Destinatario</th>
                      <th>Precio</th>
                      <th>Estado</th>
                      <th>Acción</th>
                    </tr>
                  </thead>
                  <tbody>
                    {filteredOrders.map((row) => (
                      <tr key={row.id}>
                        <td><span className="code">{row.code}</span><div className="muted small">{formatDateTime(row.created_at)}</div></td>
                        <td><strong>{row.combo?.name ?? "—"}</strong></td>
                        <td>
                          <strong>{row.recipient ? `${row.recipient.first_name} ${row.recipient.last_name}` : "—"}</strong>
                          <div className="muted small">{row.customer ? `${row.customer.first_name} ${row.customer.last_name}` : ""}</div>
                        </td>
                        <td>{formatMoney(row.price_usd)}</td>
                        <td><span className={`badge ${comboOrderStatusTone(row.status)}`}>{comboOrderStatusLabel(row.status)}</span></td>
                        <td>
                          <select value={row.status} onChange={(e) => void markOrderStatus(row, e.target.value as ComboOrderStatus)}>
                            {STATUS_OPTIONS.filter((o) => o.value !== "all").map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}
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
      )}
    </div>
  );
}
