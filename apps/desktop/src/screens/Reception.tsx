import { useLiveQuery } from "dexie-react-hooks";
import { useMemo, useState, type ChangeEvent, type FormEvent, type ReactNode } from "react";
import {
  calculateInvoice,
  generatePackageCode,
  invoiceNumberFromPackage,
  type Customer,
  type Invoice as InvoiceModel,
  type InvoiceLine,
  type Package,
  type PackageItem,
  type PackagePhoto,
  type Recipient,
} from "@agencia/shared";
import { db, getMeta, logChange } from "../db";
import { addDaysLocal, formatMoney, formatWeight, todayLocal } from "../lib/format";
import { Invoice, type InvoiceLineView } from "../components/Invoice";

interface ItemDraft {
  key: string;
  categoryId: string;
  weight: string;
  description: string;
}

const firstCategory = "11111111-1111-4111-8111-111111111111";

function newItem(): ItemDraft {
  return { key: crypto.randomUUID(), categoryId: firstCategory, weight: "", description: "" };
}

interface FormState {
  customerFirstName: string;
  customerLastName: string;
  customerPhone: string;
  customerAddress: string;
  recipientFirstName: string;
  recipientLastName: string;
  recipientSecondLastName: string;
  identityCard: string;
  phonePrimary: string;
  phoneSecondary: string;
  addressLine: string;
  province: string;
  municipality: string;
  reparto: string;
  reference: string;
  latitude: string;
  longitude: string;
  packageDescription: string;
  expectedShipDate: string;
  expectedDeliveryDate: string;
  notes: string;
  photoDataUrl: string | null;
}

function initialForm(): FormState {
  return {
    customerFirstName: "",
    customerLastName: "",
    customerPhone: "",
    customerAddress: "",
    recipientFirstName: "",
    recipientLastName: "",
    recipientSecondLastName: "",
    identityCard: "",
    phonePrimary: "",
    phoneSecondary: "",
    addressLine: "",
    province: "Holguín",
    municipality: "",
    reparto: "",
    reference: "",
    latitude: "",
    longitude: "",
    packageDescription: "",
    expectedShipDate: addDaysLocal(2),
    expectedDeliveryDate: addDaysLocal(7),
    notes: "",
    photoDataUrl: null,
  };
}

interface Saved {
  customer: Customer;
  recipient: Recipient;
  pkg: Package;
  invoice: InvoiceModel;
  lines: InvoiceLineView[];
}

interface Props {
  onDone?: () => void;
}

export function Reception({ onDone }: Props) {
  const [form, setForm] = useState<FormState>(initialForm);
  const [items, setItems] = useState<ItemDraft[]>([newItem()]);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState<Saved | null>(null);

  const categories = useLiveQuery(() => db.categories.orderBy("sort_order").toArray(), []);
  const tariffs = useLiveQuery(() => db.tariffs.toArray(), []);
  const companyName = useLiveQuery(() => getMeta("companyName"), []);
  const companyAddress = useLiveQuery(() => getMeta("companyAddress"), []);
  const companyPhone = useLiveQuery(() => getMeta("companyPhone"), []);
  const companyLogo = useLiveQuery(() => getMeta("companyLogo"), []);

  const categoryName = useMemo(() => {
    const map = new Map<string, string>();
    for (const category of categories ?? []) {
      map.set(category.id, category.name);
    }
    return (id: string) => map.get(id) ?? "Sin categoría";
  }, [categories]);

  const calc = useMemo(() => {
    const weights = items.map((item) => ({
      categoryId: item.categoryId,
      weightLb: Number.parseFloat(item.weight.replace(",", ".")) || 0,
      description: item.description || null,
    }));
    return calculateInvoice(weights, tariffs ?? [], todayLocal());
  }, [items, tariffs]);

  function set<K extends keyof FormState>(field: K, value: FormState[K]) {
    setForm((prev) => ({ ...prev, [field]: value }));
  }

  function updateItem(key: string, patch: Partial<ItemDraft>) {
    setItems((prev) => prev.map((item) => (item.key === key ? { ...item, ...patch } : item)));
  }

  function onPhoto(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => set("photoDataUrl", String(reader.result));
    reader.readAsDataURL(file);
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);

    if (!form.customerFirstName.trim() || !form.customerLastName.trim()) {
      setError("Completa el nombre y los apellidos del cliente.");
      return;
    }
    if (!form.recipientFirstName.trim() || !form.recipientLastName.trim()) {
      setError("Completa el nombre y el primer apellido del destinatario.");
      return;
    }
    if (!form.addressLine.trim()) {
      setError("La dirección del destinatario es obligatoria.");
      return;
    }
    if (!form.packageDescription.trim()) {
      setError("Describe el contenido del paquete.");
      return;
    }
    if (calc.totalWeightLb <= 0) {
      setError("Agrega al menos una categoría con peso mayor que cero.");
      return;
    }

    setSaving(true);
    try {
      const now = new Date().toISOString();
      const code = generatePackageCode();
      const customerId = crypto.randomUUID();
      const recipientId = crypto.randomUUID();
      const packageId = crypto.randomUUID();
      const invoiceId = crypto.randomUUID();

      const customer: Customer = {
        id: customerId,
        first_name: form.customerFirstName.trim(),
        last_name: form.customerLastName.trim(),
        phone: form.customerPhone.trim() || null,
        address: form.customerAddress.trim() || null,
        notes: null,
        created_at: now,
        updated_at: now,
        deleted_at: null,
      };

      const recipient: Recipient = {
        id: recipientId,
        customer_id: customerId,
        first_name: form.recipientFirstName.trim(),
        last_name: form.recipientLastName.trim(),
        second_last_name: form.recipientSecondLastName.trim() || null,
        identity_card: form.identityCard.trim() || null,
        phone_primary: form.phonePrimary.trim() || null,
        phone_secondary: form.phoneSecondary.trim() || null,
        phones_extra: [],
        address_line: form.addressLine.trim(),
        province: form.province.trim() || null,
        municipality: form.municipality.trim() || null,
        reparto: form.reparto.trim() || null,
        address_reference: form.reference.trim() || null,
        latitude: form.latitude.trim() ? Number.parseFloat(form.latitude) : null,
        longitude: form.longitude.trim() ? Number.parseFloat(form.longitude) : null,
        location_notes: null,
        created_at: now,
        updated_at: now,
        deleted_at: null,
      };

      const pkg: Package = {
        id: packageId,
        code,
        customer_id: customerId,
        recipient_id: recipientId,
        description: form.packageDescription.trim(),
        total_weight_lb: calc.totalWeightLb,
        status: "received",
        received_at: now,
        expected_ship_date: form.expectedShipDate || null,
        expected_delivery_date: form.expectedDeliveryDate || null,
        shipped_at: null,
        delivered_at: null,
        notes: form.notes.trim() || null,
        created_by: null,
        created_at: now,
        updated_at: now,
        deleted_at: null,
      };

      const packageItems: PackageItem[] = items
        .map((item) => ({
          id: crypto.randomUUID(),
          package_id: packageId,
          category_id: item.categoryId,
          description: item.description.trim() || null,
          weight_lb: Number.parseFloat(item.weight.replace(",", ".")) || 0,
          declared_value: null,
          created_at: now,
          updated_at: now,
          deleted_at: null,
        }))
        .filter((item) => item.weight_lb > 0);

      const invoice: InvoiceModel = {
        id: invoiceId,
        package_id: packageId,
        invoice_number: invoiceNumberFromPackage(code),
        issued_at: now,
        reception_date: todayLocal(),
        ship_date: form.expectedShipDate || null,
        total_weight_lb: calc.totalWeightLb,
        subtotal_amount: calc.subtotal,
        total_amount: calc.subtotal,
        currency: calc.currency,
        notes: null,
        created_at: now,
        updated_at: now,
        deleted_at: null,
      };

      const invoiceLines: InvoiceLine[] = calc.lines.map((line) => ({
        id: crypto.randomUUID(),
        invoice_id: invoiceId,
        category_id: line.categoryId,
        description: line.description,
        weight_lb: line.weightLb,
        unit_price: line.unitPrice,
        line_total: line.lineTotal,
        created_at: now,
        updated_at: now,
        deleted_at: null,
      }));

      const photo: PackagePhoto | null = form.photoDataUrl
        ? {
            id: crypto.randomUUID(),
            package_id: packageId,
            kind: "package",
            storage_path: null,
            local_path: form.photoDataUrl,
            caption: "Paquete listo para enviar",
            taken_at: now,
            created_at: now,
            updated_at: now,
            deleted_at: null,
          }
        : null;

      await db.transaction(
        "rw",
        [db.customers, db.recipients, db.packages, db.packageItems, db.invoices, db.invoiceLines, db.packagePhotos, db.outbox],
        async () => {
          await db.customers.add(customer);
          await db.recipients.add(recipient);
          await db.packages.add(pkg);
          await db.packageItems.bulkAdd(packageItems);
          await db.invoices.add(invoice);
          await db.invoiceLines.bulkAdd(invoiceLines);
          if (photo) await db.packagePhotos.add(photo);

          await logChange("customers", customer.id, "insert", customer, now);
          await logChange("recipients", recipient.id, "insert", recipient, now);
          await logChange("packages", pkg.id, "insert", pkg, now);
          for (const item of packageItems) {
            await logChange("package_items", item.id, "insert", item, now);
          }
          await logChange("invoices", invoice.id, "insert", invoice, now);
          for (const line of invoiceLines) {
            await logChange("invoice_lines", line.id, "insert", line, now);
          }
          if (photo) await logChange("package_photos", photo.id, "insert", photo, now);
        },
      );

      setSaved({
        customer,
        recipient,
        pkg,
        invoice,
        lines: calc.lines.map((line) => ({
          categoryName: categoryName(line.categoryId),
          weightLb: line.weightLb,
          unitPrice: line.unitPrice,
          lineTotal: line.lineTotal,
          unit: line.unit,
        })),
      });
      setForm(initialForm());
      setItems([newItem()]);
    } catch (err) {
      setError(err instanceof Error ? err.message : "No se pudo guardar la recepción.");
    } finally {
      setSaving(false);
    }
  }

  if (saved) {
    return (
      <div className="stack">
        <section className="card success-card no-print">
          <div>
            <span className="badge tone-green">Recepción guardada</span>
            <h1>Paquete {saved.pkg.code}</h1>
            <p className="muted">
              Se guardó localmente y quedó en la cola de sincronización. Imprime la factura o registra otra recepción.
            </p>
          </div>
          <div className="row gap">
            <button className="btn" onClick={() => window.print()}>Imprimir factura</button>
            <button className="btn" onClick={() => setSaved(null)}>Registrar otra</button>
            {onDone ? <button className="btn btn-primary" onClick={onDone}>Ver paquetes</button> : null}
          </div>
        </section>

        <Invoice
          companyName={companyName ?? "Agencia de Envíos Miami-Holguín"}
          companyAddress={companyAddress ?? ""}
          companyPhone={companyPhone ?? ""}
          companyLogo={companyLogo}
          invoice={saved.invoice}
          pkg={saved.pkg}
          customer={saved.customer}
          recipient={saved.recipient}
          lines={saved.lines}
        />
      </div>
    );
  }

  return (
    <form className="stack" onSubmit={handleSubmit}>
      <section className="hero compact">
        <div>
          <p className="eyebrow">Nueva recepción</p>
          <h1>Registrar cliente, destinatario y paquete</h1>
          <p className="muted">Los datos se guardan en este equipo aunque no haya internet.</p>
        </div>
      </section>

      <div className="reception-grid">
        <div className="stack">
          <section className="card">
            <div className="card-head">
              <h2>1. Cliente en Miami</h2>
            </div>
            <div className="form-grid">
              <Field label="Nombre" required>
                <input value={form.customerFirstName} onChange={(e) => set("customerFirstName", e.target.value)} placeholder="Nombre" />
              </Field>
              <Field label="Apellidos" required>
                <input value={form.customerLastName} onChange={(e) => set("customerLastName", e.target.value)} placeholder="Apellidos" />
              </Field>
              <Field label="Teléfono">
                <input value={form.customerPhone} onChange={(e) => set("customerPhone", e.target.value)} placeholder="+1 ..." />
              </Field>
              <Field label="Domicilio">
                <input value={form.customerAddress} onChange={(e) => set("customerAddress", e.target.value)} placeholder="Dirección en Miami" />
              </Field>
            </div>
          </section>

          <section className="card">
            <div className="card-head">
              <h2>2. Destinatario en Holguín</h2>
            </div>
            <div className="form-grid">
              <Field label="Nombre" required>
                <input value={form.recipientFirstName} onChange={(e) => set("recipientFirstName", e.target.value)} />
              </Field>
              <Field label="Primer apellido" required>
                <input value={form.recipientLastName} onChange={(e) => set("recipientLastName", e.target.value)} />
              </Field>
              <Field label="Segundo apellido">
                <input value={form.recipientSecondLastName} onChange={(e) => set("recipientSecondLastName", e.target.value)} />
              </Field>
              <Field label="Carné de identidad">
                <input value={form.identityCard} onChange={(e) => set("identityCard", e.target.value)} />
              </Field>
              <Field label="Teléfono principal">
                <input value={form.phonePrimary} onChange={(e) => set("phonePrimary", e.target.value)} placeholder="+53 ..." />
              </Field>
              <Field label="Teléfono secundario">
                <input value={form.phoneSecondary} onChange={(e) => set("phoneSecondary", e.target.value)} />
              </Field>
              <Field label="Dirección exacta" required className="span-2">
                <input value={form.addressLine} onChange={(e) => set("addressLine", e.target.value)} placeholder="Calle, número, entre calles" />
              </Field>
              <Field label="Provincia">
                <input value={form.province} onChange={(e) => set("province", e.target.value)} />
              </Field>
              <Field label="Municipio">
                <input value={form.municipality} onChange={(e) => set("municipality", e.target.value)} placeholder="Holguín, Báguanos…" />
              </Field>
              <Field label="Reparto">
                <input value={form.reparto} onChange={(e) => set("reparto", e.target.value)} />
              </Field>
              <Field label="Referencia">
                <input value={form.reference} onChange={(e) => set("reference", e.target.value)} placeholder="Casa de dos plantas, portón azul…" />
              </Field>
              <Field label="Latitud">
                <input value={form.latitude} onChange={(e) => set("latitude", e.target.value)} placeholder="20.8872" inputMode="decimal" />
              </Field>
              <Field label="Longitud">
                <input value={form.longitude} onChange={(e) => set("longitude", e.target.value)} placeholder="-76.2631" inputMode="decimal" />
              </Field>
            </div>
            <p className="muted small">
              El mapa interactivo para marcar la ubicación se integrará en la siguiente fase. Por ahora puedes pegar las coordenadas.
            </p>
          </section>

          <section className="card">
            <div className="card-head">
              <h2>3. Paquete</h2>
            </div>
            <div className="form-grid">
              <Field label="Descripción del contenido" required className="span-2">
                <textarea value={form.packageDescription} onChange={(e) => set("packageDescription", e.target.value)} rows={2} />
              </Field>
              <Field label="Fecha de envío">
                <input type="date" value={form.expectedShipDate} onChange={(e) => set("expectedShipDate", e.target.value)} />
              </Field>
              <Field label="Entrega aproximada">
                <input type="date" value={form.expectedDeliveryDate} onChange={(e) => set("expectedDeliveryDate", e.target.value)} />
              </Field>
              <Field label="Notas" className="span-2">
                <input value={form.notes} onChange={(e) => set("notes", e.target.value)} placeholder="Observaciones internas" />
              </Field>
            </div>

            <div className="items-head">
              <h3>Peso por categoría</h3>
              <button type="button" className="btn btn-ghost" onClick={() => setItems((prev) => [...prev, newItem()])}>
                + Agregar categoría
              </button>
            </div>

            <div className="items">
              {items.map((item, index) => (
                <div className="item-row" key={item.key}>
                  <span className="item-index">{index + 1}</span>
                  <select value={item.categoryId} onChange={(e) => updateItem(item.key, { categoryId: e.target.value })}>
                    {(categories ?? []).map((category) => (
                      <option key={category.id} value={category.id}>{category.name}</option>
                    ))}
                  </select>
                  <input
                    value={item.weight}
                    onChange={(e) => updateItem(item.key, { weight: e.target.value })}
                    placeholder="Peso (lb)"
                    inputMode="decimal"
                  />
                  <input
                    value={item.description}
                    onChange={(e) => updateItem(item.key, { description: e.target.value })}
                    placeholder="Detalle (opcional)"
                  />
                  <button
                    type="button"
                    className="icon-btn"
                    aria-label="Quitar categoría"
                    onClick={() => setItems((prev) => (prev.length === 1 ? prev : prev.filter((i) => i.key !== item.key)))}
                  >
                    ×
                  </button>
                </div>
              ))}
            </div>

            <div className="photo-row">
              <label className="photo-picker">
                <span>Foto del paquete</span>
                <input type="file" accept="image/*" onChange={onPhoto} />
              </label>
              {form.photoDataUrl ? (
                <div className="photo-preview">
                  <img src={form.photoDataUrl} alt="Vista previa del paquete" />
                  <button type="button" className="btn btn-ghost" onClick={() => set("photoDataUrl", null)}>
                    Quitar foto
                  </button>
                </div>
              ) : (
                <p className="muted small">Opcional. Se guarda localmente como evidencia.</p>
              )}
            </div>
          </section>
        </div>

        <aside className="stack summary">
          <section className="card sticky">
            <h2>Resumen</h2>
            <div className="summary-row"><span>Peso total</span><strong>{formatWeight(calc.totalWeightLb)}</strong></div>
            <div className="summary-row"><span>Tarifa total</span><strong>{formatMoney(calc.subtotal, calc.currency)}</strong></div>
            <div className="summary-lines">
              {calc.lines.map((line, index) => (
                <div className="summary-line" key={index}>
                  <span>{categoryName(line.categoryId)}</span>
                  <span>{formatWeight(line.weightLb)}</span>
                  <strong>{formatMoney(line.lineTotal, calc.currency)}</strong>
                </div>
              ))}
            </div>
            {calc.warnings.length > 0 ? (
              <div className="alert warn">
                {calc.warnings.map((warning, index) => <p key={index}>{warning}</p>)}
              </div>
            ) : null}
            {error ? <div className="alert error">{error}</div> : null}
            <button
              className="btn btn-primary btn-block"
              type="submit"
              disabled={saving || categories === undefined || tariffs === undefined}
            >
              {saving ? "Guardando…" : categories === undefined || tariffs === undefined ? "Cargando tarifas…" : "Guardar recepción"}
            </button>
            <p className="muted small">
              Se generará un código de paquete y una factura. El precio usa las tarifas configuradas.
            </p>
          </section>
        </aside>
      </div>
    </form>
  );
}

function Field({
  label,
  required,
  className,
  children,
}: {
  label: string;
  required?: boolean;
  className?: string;
  children: ReactNode;
}) {
  return (
    <label className={`field ${className ?? ""}`}>
      <span>{label}{required ? <em> *</em> : null}</span>
      {children}
    </label>
  );
}
