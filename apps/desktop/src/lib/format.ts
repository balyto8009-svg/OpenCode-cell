import type {
  ComboOrderStatus,
  DeliveryStatus,
  PackageStatus,
  RemittanceStatus,
  TrackingEventType,
} from "@agencia/shared";

export function formatMoney(value: number, currency = "USD"): string {
  return new Intl.NumberFormat("en-US", { style: "currency", currency }).format(value);
}

export function formatWeight(lb: number): string {
  return `${new Intl.NumberFormat("es-ES", { maximumFractionDigits: 3 }).format(lb)} lb`;
}

export function formatDate(value: string | null | undefined): string {
  if (!value) return "—";
  const date = value.length <= 10 ? new Date(`${value}T12:00:00`) : new Date(value);
  if (Number.isNaN(date.getTime())) return "—";
  return new Intl.DateTimeFormat("es-ES", { day: "2-digit", month: "short", year: "numeric" }).format(date);
}

export function formatDateTime(value: string | null | undefined): string {
  if (!value) return "—";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "—";
  return new Intl.DateTimeFormat("es-ES", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  }).format(date);
}

/** Fecha local en formato YYYY-MM-DD (no UTC, para no adelantar/atrasar el día). */
export function todayLocal(): string {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, "0");
  const d = String(now.getDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

export function addDaysLocal(days: number, from = new Date()): string {
  const date = new Date(from);
  date.setDate(date.getDate() + days);
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, "0");
  const d = String(date.getDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

const PACKAGE_STATUS: Record<PackageStatus, string> = {
  draft: "Borrador",
  received: "Recibido",
  bagged: "En bulto",
  shipped: "Enviado",
  arrived: "Llegó",
  out_for_delivery: "En reparto",
  delivered: "Entregado",
  cancelled: "Cancelado",
};

export function packageStatusLabel(status: PackageStatus): string {
  return PACKAGE_STATUS[status] ?? status;
}

export function packageStatusTone(status: PackageStatus): string {
  switch (status) {
    case "delivered":
      return "tone-green";
    case "cancelled":
      return "tone-red";
    case "received":
    case "bagged":
      return "tone-blue";
    case "shipped":
    case "arrived":
    case "out_for_delivery":
      return "tone-amber";
    default:
      return "tone-gray";
  }
}

const DELIVERY_STATUS: Record<DeliveryStatus, string> = {
  pending: "Pendiente",
  in_progress: "En curso",
  delivered: "Entregado",
  failed: "Fallido",
};

export function deliveryStatusLabel(status: DeliveryStatus): string {
  return DELIVERY_STATUS[status] ?? status;
}

const REMITTANCE_STATUS: Record<RemittanceStatus, string> = {
  requested: "Solicitada",
  paid: "Pagada",
  in_transit: "En tránsito",
  out_for_delivery: "En reparto",
  delivered: "Entregada",
  cancelled: "Cancelada",
};

export function remittanceStatusLabel(status: RemittanceStatus): string {
  return REMITTANCE_STATUS[status] ?? status;
}

export function remittanceStatusTone(status: RemittanceStatus): string {
  switch (status) {
    case "delivered":
      return "tone-green";
    case "cancelled":
      return "tone-red";
    case "requested":
    case "paid":
      return "tone-blue";
    case "in_transit":
    case "out_for_delivery":
      return "tone-amber";
    default:
      return "tone-gray";
  }
}

const COMBO_ORDER_STATUS: Record<ComboOrderStatus, string> = {
  requested: "Solicitada",
  confirmed: "Confirmada",
  purchasing: "Comprando",
  purchased: "Comprada",
  out_for_delivery: "En reparto",
  delivered: "Entregada",
  cancelled: "Cancelada",
};

export function comboOrderStatusLabel(status: ComboOrderStatus): string {
  return COMBO_ORDER_STATUS[status] ?? status;
}

export function comboOrderStatusTone(status: ComboOrderStatus): string {
  switch (status) {
    case "delivered":
      return "tone-green";
    case "cancelled":
      return "tone-red";
    case "requested":
    case "confirmed":
      return "tone-blue";
    case "purchasing":
    case "purchased":
    case "out_for_delivery":
      return "tone-amber";
    default:
      return "tone-gray";
  }
}

const TRACKING_TYPE: Record<TrackingEventType, string> = {
  creacion: "Creado",
  recibido: "Recibido en Miami",
  consolidado: "Consolidado en bulto",
  en_transito: "En tránsito",
  llegada_cuba: "Llegó a Cuba",
  en_reparto: "En reparto",
  entregado: "Entregado",
  incidencia: "Incidencia",
};

export function trackingTypeLabel(type: TrackingEventType): string {
  return TRACKING_TYPE[type] ?? type;
}

export function downloadJson(filename: string, data: unknown): void {
  const blob = new Blob([JSON.stringify(data, null, 2)], { type: "application/json" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}
