import type { Customer, Invoice as InvoiceModel, Package, Recipient } from "@agencia/shared";
import { formatDate, formatMoney, formatWeight } from "../lib/format";

export interface InvoiceLineView {
  categoryName: string;
  weightLb: number;
  unitPrice: number;
  lineTotal: number;
  unit: string | null;
}

interface Props {
  companyName: string;
  companyAddress: string;
  companyPhone: string;
  companyLogo?: string | null;
  invoice: InvoiceModel;
  pkg: Package;
  customer: Customer;
  recipient: Recipient;
  lines: InvoiceLineView[];
}

export function Invoice({
  companyName,
  companyAddress,
  companyPhone,
  companyLogo,
  invoice,
  pkg,
  customer,
  recipient,
  lines,
}: Props) {
  const mapsUrl =
    recipient.latitude !== null && recipient.longitude !== null
      ? `https://www.google.com/maps?q=${recipient.latitude},${recipient.longitude}`
      : null;
  const geoUrl =
    recipient.latitude !== null && recipient.longitude !== null
      ? `geo:${recipient.latitude},${recipient.longitude}?q=${recipient.latitude},${recipient.longitude}`
      : null;

  return (
    <article className="invoice-print" id="invoice-print">
      <header className="invoice-head">
        <div className="invoice-company">
          <div className="invoice-logo" aria-hidden="true">
            {companyLogo ? <img src={companyLogo} alt="Logo de la empresa" /> : "📦"}
          </div>
          <div>
            <h2>{companyName}</h2>
            <p>{companyAddress || "Dirección de la agencia"}</p>
            <p>{companyPhone || "Teléfono de la agencia"}</p>
          </div>
        </div>
        <div className="invoice-meta">
          <div className="invoice-code">{pkg.code}</div>
          <table>
            <tbody>
              <tr><th>Recepción</th><td>{formatDate(invoice.reception_date)}</td></tr>
              <tr><th>Envío</th><td>{formatDate(invoice.ship_date)}</td></tr>
              <tr><th>Peso total</th><td>{formatWeight(invoice.total_weight_lb)}</td></tr>
              <tr><th>Total</th><td><strong>{formatMoney(invoice.total_amount, invoice.currency)}</strong></td></tr>
            </tbody>
          </table>
        </div>
      </header>

      <section className="invoice-parties">
        <div>
          <h3>Destinatario</h3>
          <p><strong>{recipient.first_name} {recipient.last_name} {recipient.second_last_name ?? ""}</strong></p>
          {recipient.identity_card ? <p>CI: {recipient.identity_card}</p> : null}
          <p>{recipient.address_line}</p>
          <p>
            {[recipient.reparto, recipient.municipality, recipient.province].filter(Boolean).join(", ")}
          </p>
          {recipient.address_reference ? <p className="muted">Ref: {recipient.address_reference}</p> : null}
          {recipient.phone_primary ? (
            <p>Tel: <a href={`tel:${recipient.phone_primary}`}>{recipient.phone_primary}</a></p>
          ) : null}
          {recipient.phone_secondary ? (
            <p>Tel: <a href={`tel:${recipient.phone_secondary}`}>{recipient.phone_secondary}</a></p>
          ) : null}
        </div>
        <div>
          <h3>Cliente</h3>
          <p><strong>{customer.first_name} {customer.last_name}</strong></p>
          <p>{customer.address ?? ""}</p>
          {customer.phone ? (
            <p>Tel: <a href={`tel:${customer.phone}`}>{customer.phone}</a></p>
          ) : null}
        </div>
      </section>

      <section className="invoice-body">
        <h3>Contenido del paquete</h3>
        <p className="muted">{pkg.description}</p>
        <table className="invoice-lines">
          <thead>
            <tr>
              <th>Categoría</th>
              <th>Peso</th>
              <th>Precio</th>
              <th className="right">Importe</th>
            </tr>
          </thead>
          <tbody>
            {lines.map((line, index) => (
              <tr key={index}>
                <td>{line.categoryName}</td>
                <td>{formatWeight(line.weightLb)}</td>
                <td>{formatMoney(line.unitPrice, invoice.currency)} / {line.unit ?? "lb"}</td>
                <td className="right">{formatMoney(line.lineTotal, invoice.currency)}</td>
              </tr>
            ))}
          </tbody>
          <tfoot>
            <tr>
              <th colSpan={3}>Total</th>
              <td className="right"><strong>{formatMoney(invoice.total_amount, invoice.currency)}</strong></td>
            </tr>
          </tfoot>
        </table>
      </section>

      <footer className="invoice-foot">
        <div className="invoice-links">
          {mapsUrl ? <a href={mapsUrl} target="_blank" rel="noreferrer">Ver ubicación en el mapa</a> : null}
          {geoUrl ? <a href={geoUrl}>Abrir en la app de mapas</a> : null}
        </div>
        <p>Gracias por elegirnos como su agencia de envíos.</p>
      </footer>
    </article>
  );
}
