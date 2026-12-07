import { useLiveQuery } from "dexie-react-hooks";
import { useEffect, useState, type ChangeEvent } from "react";
import { db, getMeta, setMeta } from "../db";
import { downloadJson, formatDateTime } from "../lib/format";
import { syncNow } from "../services/sync";

export function Settings() {
  const [companyName, setCompanyName] = useState("");
  const [companyAddress, setCompanyAddress] = useState("");
  const [companyPhone, setCompanyPhone] = useState("");
  const [companyEmail, setCompanyEmail] = useState("");
  const [companyLogo, setCompanyLogo] = useState("");
  const [supabaseUrl, setSupabaseUrl] = useState("");
  const [supabaseKey, setSupabaseKey] = useState("");
  const [savedMessage, setSavedMessage] = useState<string | null>(null);
  const [syncing, setSyncing] = useState(false);
  const [syncMessage, setSyncMessage] = useState<string | null>(null);
  const [lastSyncAt, setLastSyncAt] = useState<string | null>(null);

  const pending = useLiveQuery(() => db.outbox.orderBy("clientUpdatedAt").reverse().toArray(), []);
  const counts = useLiveQuery(async () => {
    const [customers, recipients, packages, bags, invoices, remittances, combos, comboOrders, trackingEvents, notifications] = await Promise.all([
      db.customers.count(),
      db.recipients.count(),
      db.packages.count(),
      db.bags.count(),
      db.invoices.count(),
      db.remittances.count(),
      db.combos.count(),
      db.comboOrders.count(),
      db.trackingEvents.count(),
      db.notifications.count(),
    ]);
    return { customers, recipients, packages, bags, invoices, remittances, combos, comboOrders, trackingEvents, notifications };
  }, []);

  useEffect(() => {
    void (async () => {
      setCompanyName((await getMeta("companyName")) ?? "Agencia de Envíos Miami-Holguín");
      setCompanyAddress((await getMeta("companyAddress")) ?? "");
      setCompanyPhone((await getMeta("companyPhone")) ?? "");
      setCompanyEmail((await getMeta("companyEmail")) ?? "");
      setCompanyLogo((await getMeta("companyLogo")) ?? "");
      setSupabaseUrl((await getMeta("supabaseUrl")) ?? "");
      setSupabaseKey((await getMeta("supabaseKey")) ?? "");
      setLastSyncAt(await getMeta("lastSyncAt"));
    })();
  }, []);

  async function saveCompany() {
    await setMeta("companyName", companyName);
    await setMeta("companyAddress", companyAddress);
    await setMeta("companyPhone", companyPhone);
    await setMeta("companyEmail", companyEmail);
    await setMeta("companyLogo", companyLogo);
    setSavedMessage("Datos de la empresa guardados.");
  }

  async function handleSync() {
    setSyncing(true);
    setSyncMessage(null);
    try {
      await setMeta("supabaseUrl", supabaseUrl.trim());
      await setMeta("supabaseKey", supabaseKey.trim());
      const result = await syncNow();
      setLastSyncAt(result.finishedAt);
      const summary = `${result.pushed} subido(s), ${result.pulled} bajado(s)`;
      if (result.errors.length > 0) {
        setSyncMessage(`Sincronización parcial: ${summary}. Errores: ${result.errors.join(" | ")}`);
      } else {
        const conflicts = result.conflicts > 0 ? `, ${result.conflicts} conflicto(s) conservados` : "";
        setSyncMessage(`Sincronización completa: ${summary}${conflicts}.`);
      }
    } catch (error) {
      setSyncMessage(error instanceof Error ? error.message : "No se pudo sincronizar.");
    } finally {
      setSyncing(false);
    }
  }

  function onLogo(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => setCompanyLogo(String(reader.result));
    reader.readAsDataURL(file);
  }

  async function saveSupabase() {
    await setMeta("supabaseUrl", supabaseUrl.trim());
    await setMeta("supabaseKey", supabaseKey.trim());
    setSavedMessage("Configuración de Supabase guardada. Ya puedes sincronizar.");
  }

  async function exportBackup() {
    const data = {
      exported_at: new Date().toISOString(),
      customers: await db.customers.toArray(),
      recipients: await db.recipients.toArray(),
      packages: await db.packages.toArray(),
      package_items: await db.packageItems.toArray(),
      package_photos: await db.packagePhotos.toArray(),
      invoices: await db.invoices.toArray(),
      invoice_lines: await db.invoiceLines.toArray(),
      bags: await db.bags.toArray(),
      bag_packages: await db.bagPackages.toArray(),
      bag_photos: await db.bagPhotos.toArray(),
      deliveries: await db.deliveries.toArray(),
      delivery_photos: await db.deliveryPhotos.toArray(),
      remittances: await db.remittances.toArray(),
      combos: await db.combos.toArray(),
      combo_items: await db.comboItems.toArray(),
      combo_orders: await db.comboOrders.toArray(),
      tracking_events: await db.trackingEvents.toArray(),
      notifications: await db.notifications.toArray(),
      provinces: await db.provinces.toArray(),
      municipalities: await db.municipalities.toArray(),
      exchange_rates: await db.exchangeRates.toArray(),
    };
    downloadJson(`respaldo-agencia-${new Date().toISOString().slice(0, 10)}.json`, data);
  }

  return (
    <div className="stack">
      <section className="hero compact">
        <div>
          <p className="eyebrow">Configuración</p>
          <h1>Ajustes de la agencia</h1>
          <p className="muted">Datos de la empresa, conexión con Supabase y estado de la sincronización.</p>
        </div>
      </section>

      {savedMessage ? <div className="alert success">{savedMessage}</div> : null}

      <div className="settings-grid">
        <section className="card">
          <h2>Datos de la empresa</h2>
          <p className="muted small">Aparecen en la factura y en las etiquetas de los bultos.</p>
          <div className="stack">
            <label className="field"><span>Nombre</span><input value={companyName} onChange={(e) => setCompanyName(e.target.value)} /></label>
            <label className="field"><span>Dirección</span><input value={companyAddress} onChange={(e) => setCompanyAddress(e.target.value)} /></label>
            <label className="field"><span>Teléfono</span><input value={companyPhone} onChange={(e) => setCompanyPhone(e.target.value)} /></label>
            <label className="field"><span>Correo</span><input value={companyEmail} onChange={(e) => setCompanyEmail(e.target.value)} /></label>
            <div className="logo-row">
              <div className="logo-preview">{companyLogo ? <img src={companyLogo} alt="Logo" /> : "📦"}</div>
              <label className="photo-picker">
                <span>Logo de la empresa</span>
                <input type="file" accept="image/*" onChange={onLogo} />
              </label>
              {companyLogo ? (
                <button className="btn btn-ghost" type="button" onClick={() => setCompanyLogo("")}>Quitar</button>
              ) : null}
            </div>
            <button className="btn btn-primary" onClick={saveCompany}>Guardar datos</button>
          </div>
        </section>

        <section className="card">
          <h2>Supabase</h2>
          <p className="muted small">
            Pega la URL del proyecto y la clave pública (anon). No uses la clave de servicio en la aplicación.
          </p>
          <div className="stack">
            <label className="field"><span>URL del proyecto</span><input value={supabaseUrl} onChange={(e) => setSupabaseUrl(e.target.value)} placeholder="https://xxxx.supabase.co" /></label>
            <label className="field"><span>Clave anon</span><input value={supabaseKey} onChange={(e) => setSupabaseKey(e.target.value)} placeholder="eyJhbGciOi…" /></label>
            <div className="row gap">
              <button className="btn" onClick={saveSupabase}>Guardar conexión</button>
              <button
                className="btn btn-primary"
                onClick={handleSync}
                disabled={syncing || !supabaseUrl.trim() || !supabaseKey.trim()}
              >
                {syncing ? "Sincronizando…" : "Sincronizar ahora"}
              </button>
            </div>
            <p className="muted small">
              {lastSyncAt ? `Última sincronización: ${formatDateTime(lastSyncAt)}` : "Aún no se ha sincronizado."}
            </p>
            {syncMessage ? (
              <div className={`alert ${syncMessage.startsWith("Sincronización completa") ? "success" : "warn"}`}>
                <p>{syncMessage}</p>
              </div>
            ) : null}
            <div className="alert warn">
              <p>Las políticas RLS actuales son abiertas: sirven para desarrollo. Antes de producción hay que limitarlas por rol.</p>
            </div>
          </div>
        </section>

        <section className="card">
          <h2>Datos locales</h2>
          <div className="summary-row"><span>Clientes</span><strong>{counts?.customers ?? 0}</strong></div>
          <div className="summary-row"><span>Destinatarios</span><strong>{counts?.recipients ?? 0}</strong></div>
          <div className="summary-row"><span>Paquetes</span><strong>{counts?.packages ?? 0}</strong></div>
          <div className="summary-row"><span>Facturas</span><strong>{counts?.invoices ?? 0}</strong></div>
          <div className="summary-row"><span>Bultos</span><strong>{counts?.bags ?? 0}</strong></div>
          <div className="summary-row"><span>Remesas</span><strong>{counts?.remittances ?? 0}</strong></div>
          <div className="summary-row"><span>Combos</span><strong>{counts?.combos ?? 0}</strong></div>
          <div className="summary-row"><span>Órdenes de combo</span><strong>{counts?.comboOrders ?? 0}</strong></div>
          <div className="summary-row"><span>Eventos tracking</span><strong>{counts?.trackingEvents ?? 0}</strong></div>
          <div className="summary-row"><span>Notificaciones</span><strong>{counts?.notifications ?? 0}</strong></div>
          <button className="btn" onClick={exportBackup}>Exportar respaldo JSON</button>
        </section>

        <section className="card">
          <h2>Cola de sincronización</h2>
          <p className="muted small">{(pending ?? []).length} cambio(s) pendientes de subir a Supabase.</p>
          {pending === undefined ? (
            <p className="muted">Cargando…</p>
          ) : pending.length === 0 ? (
            <p className="muted">No hay cambios pendientes.</p>
          ) : (
            <div className="queue">
              {pending.slice(0, 12).map((entry) => (
                <div className="queue-row" key={entry.id}>
                  <span className="badge tone-gray">{entry.entity}</span>
                  <span>{entry.operation}</span>
                  <span className="muted small">{formatDateTime(entry.clientUpdatedAt)}</span>
                </div>
              ))}
              {pending.length > 12 ? <p className="muted small">y {pending.length - 12} más…</p> : null}
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
