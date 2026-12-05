import { useLiveQuery } from "dexie-react-hooks";
import { useMemo, useState, type FormEvent } from "react";
import { generateBagCode, type Bag, type BagPackage, type Package, type Recipient } from "@agencia/shared";
import { db, getMeta, logChange } from "../db";
import { addDaysLocal, formatDate, formatWeight, packageStatusLabel, packageStatusTone } from "../lib/format";

interface BagRow extends Bag {
  packages: Package[];
  packageCount: number;
  computedWeight: number;
}

export function Bags() {
  const [flightDate, setFlightDate] = useState(addDaysLocal(2));
  const [notes, setNotes] = useState("");
  const [selectedBag, setSelectedBag] = useState("");
  const [selectedPackage, setSelectedPackage] = useState("");
  const [printBag, setPrintBag] = useState<BagRow | null>(null);
  const [error, setError] = useState<string | null>(null);

  const companyName = useLiveQuery(() => getMeta("companyName"), []);

  const bags = useLiveQuery<BagRow[]>(async () => {
    const allBags = await db.bags.orderBy("created_at").reverse().toArray();
    const links = await db.bagPackages.toArray();
    const packages = await db.packages.bulkGet([...new Set(links.map((l) => l.package_id))]);
    const pkgMap = new Map<string, Package>();
    for (const pkg of packages) {
      if (pkg) pkgMap.set(pkg.id, pkg);
    }
    const byBag = new Map<string, Package[]>();
    for (const link of links) {
      const pkg = pkgMap.get(link.package_id);
      if (!pkg) continue;
      const list = byBag.get(link.bag_id) ?? [];
      list.push(pkg);
      byBag.set(link.bag_id, list);
    }
    return allBags.map((bag) => {
      const list = byBag.get(bag.id) ?? [];
      return {
        ...bag,
        packages: list,
        packageCount: list.length,
        computedWeight: list.reduce((sum, p) => sum + p.total_weight_lb, 0),
      };
    });
  }, []);

  const unassigned = useLiveQuery(async () => {
    const links = await db.bagPackages.toArray();
    const assigned = new Set(links.map((l) => l.package_id));
    const packages = await db.packages.orderBy("received_at").reverse().toArray();
    const candidates = packages.filter(
      (p) => !assigned.has(p.id) && p.status !== "delivered" && p.status !== "cancelled",
    );
    const recipients = await db.recipients.bulkGet([...new Set(candidates.map((p) => p.recipient_id))]);
    const map = new Map<string, Recipient>();
    for (const recipient of recipients) {
      if (recipient) map.set(recipient.id, recipient);
    }
    return candidates.map((p) => ({ ...p, recipient: map.get(p.recipient_id) ?? null }));
  }, []);

  const openBags = useMemo(() => (bags ?? []).filter((b) => b.status === "open"), [bags]);
  const effectiveBag = selectedBag || openBags[0]?.id || "";

  async function handleCreate(event: FormEvent) {
    event.preventDefault();
    setError(null);
    const now = new Date().toISOString();
    const bag: Bag = {
      id: crypto.randomUUID(),
      code: generateBagCode(),
      status: "open",
      destination: "Holguín",
      flight_date: flightDate || null,
      sealed_at: null,
      arrived_at: null,
      total_weight_lb: 0,
      notes: notes.trim() || null,
      created_at: now,
      updated_at: now,
      deleted_at: null,
    };
    await db.transaction("rw", [db.bags, db.outbox], async () => {
      await db.bags.add(bag);
      await logChange("bags", bag.id, "insert", bag, now);
    });
    setNotes("");
  }

  async function handleAssign(event: FormEvent) {
    event.preventDefault();
    setError(null);
    if (!effectiveBag || !selectedPackage) return;
    const now = new Date().toISOString();

    try {
      await db.transaction("rw", [db.bags, db.bagPackages, db.packages, db.outbox], async () => {
        const pkg = await db.packages.get(selectedPackage);
        const bag = await db.bags.get(effectiveBag);
        if (!pkg || !bag) throw new Error("No se encontró el paquete o el bulto.");
        if (pkg.status === "delivered" || pkg.status === "cancelled") {
          throw new Error("Ese paquete ya no se puede asignar.");
        }
        const existing = await db.bagPackages.where("package_id").equals(pkg.id).first();
        if (existing) throw new Error("Ese paquete ya está asignado a un bulto.");

        const link: BagPackage = {
          id: crypto.randomUUID(),
          bag_id: bag.id,
          package_id: pkg.id,
          assigned_at: now,
          created_at: now,
          updated_at: now,
          deleted_at: null,
        };
        await db.bagPackages.add(link);

        const updatedPackage: Package = { ...pkg, status: "bagged", updated_at: now };
        await db.packages.put(updatedPackage);

        const bagLinks = await db.bagPackages.where("bag_id").equals(bag.id).toArray();
        const bagPackages = await db.packages.bulkGet(bagLinks.map((l) => l.package_id));
        const total = Math.round(
          bagPackages.filter(Boolean).reduce((sum, p) => sum + p!.total_weight_lb, 0) * 1000,
        ) / 1000;
        const updatedBag: Bag = { ...bag, total_weight_lb: total, updated_at: now };
        await db.bags.put(updatedBag);

        await logChange("bag_packages", link.id, "insert", link, now);
        await logChange("packages", pkg.id, "update", updatedPackage, now);
        await logChange("bags", bag.id, "update", updatedBag, now);
      });
      setSelectedPackage("");
    } catch (err) {
      setError(err instanceof Error ? err.message : "No se pudo asignar el paquete.");
    }
  }

  async function sealBag(bag: BagRow) {
    const now = new Date().toISOString();
    const updated: Bag = {
      id: bag.id,
      code: bag.code,
      status: "sealed",
      destination: bag.destination,
      flight_date: bag.flight_date,
      sealed_at: now,
      arrived_at: bag.arrived_at,
      total_weight_lb: bag.total_weight_lb,
      notes: bag.notes,
      created_at: bag.created_at,
      updated_at: now,
      deleted_at: bag.deleted_at,
    };
    await db.transaction("rw", [db.bags, db.outbox], async () => {
      await db.bags.put(updated);
      await logChange("bags", updated.id, "update", updated, now);
    });
    if (selectedBag === bag.id) setSelectedBag("");
  }

  function doPrint(bag: BagRow) {
    setPrintBag(bag);
    document.body.classList.add("printing-label");
    window.setTimeout(() => {
      window.print();
      document.body.classList.remove("printing-label");
      setPrintBag(null);
    }, 80);
  }

  return (
    <div className="stack">
      <section className="hero compact">
        <div>
          <p className="eyebrow">Sede Miami · Despacho</p>
          <h1>Bultos y maletines</h1>
          <p className="muted">Agrupa paquetes hasta 50 kg, imprime el código y documenta el contenido.</p>
        </div>
      </section>

      <div className="bags-grid">
        <section className="card">
          <h2>Crear bulto</h2>
          <form className="stack" onSubmit={handleCreate}>
            <label className="field">
              <span>Fecha de vuelo</span>
              <input type="date" value={flightDate} onChange={(e) => setFlightDate(e.target.value)} />
            </label>
            <label className="field">
              <span>Notas</span>
              <input value={notes} onChange={(e) => setNotes(e.target.value)} placeholder="Observaciones del bulto" />
            </label>
            <button className="btn btn-primary" type="submit">Crear bulto</button>
          </form>

          <hr />

          <h2>Asignar paquete</h2>
          <form className="stack" onSubmit={handleAssign}>
            <label className="field">
              <span>Bulto</span>
              <select value={effectiveBag} onChange={(e) => setSelectedBag(e.target.value)}>
                {openBags.length === 0 ? <option value="">No hay bultos abiertos</option> : null}
                {openBags.map((bag) => (
                  <option key={bag.id} value={bag.id}>{bag.code} · {formatWeight(bag.computedWeight)}</option>
                ))}
              </select>
            </label>
            <label className="field">
              <span>Paquete sin asignar</span>
              <select value={selectedPackage} onChange={(e) => setSelectedPackage(e.target.value)}>
                <option value="">Selecciona un paquete</option>
                {(unassigned ?? []).map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.code} · {p.recipient?.first_name ?? ""} {p.recipient?.last_name ?? ""} · {formatWeight(p.total_weight_lb)}
                  </option>
                ))}
              </select>
            </label>
            {error ? <div className="alert error">{error}</div> : null}
            <button className="btn" type="submit" disabled={!effectiveBag || !selectedPackage}>Asignar al bulto</button>
          </form>
        </section>

        <section className="stack">
          {bags === undefined ? (
            <p className="muted">Cargando bultos…</p>
          ) : bags.length === 0 ? (
            <div className="card empty">
              <p>Todavía no hay bultos creados.</p>
            </div>
          ) : (
            bags.map((bag) => (
              <article className="card bag-card" key={bag.id}>
                <div className="bag-head">
                  <div>
                    <span className={`badge ${bag.status === "open" ? "tone-blue" : "tone-amber"}`}>
                      {bag.status === "open" ? "Abierto" : bag.status === "sealed" ? "Sellado" : bag.status}
                    </span>
                    <h3 className="code big">{bag.code}</h3>
                    <p className="muted small">
                      Vuelo {formatDate(bag.flight_date)} · {bag.packageCount} paquete(s) · {formatWeight(bag.computedWeight)}
                    </p>
                  </div>
                  <div className="row gap">
                    <button className="btn btn-ghost" onClick={() => doPrint(bag)}>Etiqueta</button>
                    {bag.status === "open" ? (
                      <button className="btn" onClick={() => sealBag(bag)}>Sellar</button>
                    ) : null}
                  </div>
                </div>

                {bag.packages.length > 0 ? (
                  <div className="table-wrap">
                    <table>
                      <thead>
                        <tr>
                          <th>Paquete</th>
                          <th>Peso</th>
                          <th>Estado</th>
                        </tr>
                      </thead>
                      <tbody>
                        {bag.packages.map((p) => (
                          <tr key={p.id}>
                            <td><span className="code">{p.code}</span></td>
                            <td>{formatWeight(p.total_weight_lb)}</td>
                            <td><span className={`badge ${packageStatusTone(p.status)}`}>{packageStatusLabel(p.status)}</span></td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                ) : (
                  <p className="muted small">Sin paquetes asignados.</p>
                )}
              </article>
            ))
          )}
        </section>
      </div>

      {printBag ? (
        <div className="bag-label-print">
          <div className="bag-label">
            <p className="bag-label-company">{companyName ?? "Agencia de Envíos Miami-Holguín"}</p>
            <h2>BULTO / MALETÍN</h2>
            <div className="bag-label-code">{printBag.code}</div>
            <p>Destino: {printBag.destination}</p>
            <p>Vuelo: {formatDate(printBag.flight_date)}</p>
            <p>Paquetes: {printBag.packageCount}</p>
            <p>Peso: {formatWeight(printBag.computedWeight)}</p>
            <p className="bag-label-note">Manifiesto fotográfico en la aplicación.</p>
          </div>
        </div>
      ) : null}
    </div>
  );
}
