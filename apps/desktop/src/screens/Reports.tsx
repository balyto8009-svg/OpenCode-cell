import { useLiveQuery } from "dexie-react-hooks";
import { db } from "../db";
import { formatMoney, formatWeight, packageStatusLabel } from "../lib/format";

export function Reports() {
  const data = useLiveQuery(async () => {
    const [packages, remittances, comboOrders, deliveries, bags] = await Promise.all([
      db.packages.toArray(),
      db.remittances.toArray(),
      db.comboOrders.toArray(),
      db.deliveries.toArray(),
      db.bags.toArray(),
    ]);

    const activePackages = packages.filter((p) => !p.deleted_at);
    const activeRemittances = remittances.filter((r) => !r.deleted_at);
    const activeOrders = comboOrders.filter((o) => !o.deleted_at);
    const activeDeliveries = deliveries.filter((d) => !d.deleted_at);
    const activeBags = bags.filter((b) => !b.deleted_at);

    const packagesByStatus = new Map<string, number>();
    let totalWeight = 0;
    for (const p of activePackages) {
      packagesByStatus.set(p.status, (packagesByStatus.get(p.status) ?? 0) + 1);
      totalWeight += p.total_weight_lb || 0;
    }

    const remittanceTotal = activeRemittances.reduce((s, r) => s + (r.amount_usd || 0), 0);
    const remittanceFees = activeRemittances.reduce((s, r) => s + (r.fee_usd || 0), 0);
    const remittanceCollected = activeRemittances.reduce((s, r) => s + (r.total_usd || 0), 0);
    const remittancesDelivered = activeRemittances.filter((r) => r.status === "delivered").length;

    const comboSales = activeOrders.reduce((s, o) => s + (o.price_usd || 0), 0);
    const comboDelivered = activeOrders.filter((o) => o.status === "delivered").length;

    const deliveriesPending = activeDeliveries.filter((d) => d.status === "pending" || d.status === "in_progress").length;
    const deliveriesDone = activeDeliveries.filter((d) => d.status === "delivered").length;

    return {
      packageCount: activePackages.length,
      totalWeight,
      packagesByStatus: [...packagesByStatus.entries()].sort((a, b) => b[1] - a[1]),
      remittanceCount: activeRemittances.length,
      remittanceTotal,
      remittanceFees,
      remittanceCollected,
      remittancesDelivered,
      comboOrderCount: activeOrders.length,
      comboSales,
      comboDelivered,
      bagCount: activeBags.length,
      deliveriesPending,
      deliveriesDone,
    };
  }, []);

  if (!data) return <div className="card"><p className="muted">Cargando…</p></div>;

  return (
    <div className="stack">
      <section className="hero compact">
        <div>
          <p className="eyebrow">Resumen</p>
          <h1>Reportes</h1>
          <p className="muted">Vista rápida de la operación local. Los totales reflejan los datos guardados en este equipo.</p>
        </div>
      </section>

      <div className="stats-grid">
        <div className="stat-card"><span className="muted small">Paquetes</span><strong>{data.packageCount}</strong><span className="muted small">{formatWeight(data.totalWeight)}</span></div>
        <div className="stat-card"><span className="muted small">Remesas</span><strong>{data.remittanceCount}</strong><span className="muted small">{formatMoney(data.remittanceCollected)} cobrados</span></div>
        <div className="stat-card"><span className="muted small">Órdenes combo</span><strong>{data.comboOrderCount}</strong><span className="muted small">{formatMoney(data.comboSales)} en ventas</span></div>
        <div className="stat-card"><span className="muted small">Entregas</span><strong>{data.deliveriesDone}</strong><span className="muted small">{data.deliveriesPending} pendientes</span></div>
      </div>

      <div className="settings-grid">
        <section className="card">
          <h2>Paquetes por estado</h2>
          {data.packagesByStatus.length === 0 ? <p className="muted">Sin paquetes.</p> : (
            <div className="stack">
              {data.packagesByStatus.map(([status, count]) => (
                <div key={status} className="summary-row"><span>{packageStatusLabel(status as any)}</span><strong>{count}</strong></div>
              ))}
            </div>
          )}
        </section>

        <section className="card">
          <h2>Remesas</h2>
          <div className="summary-row"><span>Monto enviado</span><strong>{formatMoney(data.remittanceTotal)}</strong></div>
          <div className="summary-row"><span>Comisiones</span><strong>{formatMoney(data.remittanceFees)}</strong></div>
          <div className="summary-row"><span>Total cobrado</span><strong>{formatMoney(data.remittanceCollected)}</strong></div>
          <div className="summary-row"><span>Entregadas</span><strong>{data.remittancesDelivered}</strong></div>
        </section>

        <section className="card">
          <h2>Combos y bultos</h2>
          <div className="summary-row"><span>Ventas de combos</span><strong>{formatMoney(data.comboSales)}</strong></div>
          <div className="summary-row"><span>Órdenes entregadas</span><strong>{data.comboDelivered}</strong></div>
          <div className="summary-row"><span>Bultos</span><strong>{data.bagCount}</strong></div>
        </section>
      </div>
    </div>
  );
}
