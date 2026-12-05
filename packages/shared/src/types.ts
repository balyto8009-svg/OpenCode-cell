// Tipos del dominio compartidos por la app de escritorio y la de Android.
// Reflejan el esquema de Supabase (supabase/migrations).

export type Uuid = string;
export type IsoDateTime = string; // ISO 8601 con zona, ej. 2026-12-04T14:30:00Z
export type IsoDate = string; // YYYY-MM-DD

/** Campos presentes en todas las tablas sincronizables. */
export interface Syncable {
  id: Uuid;
  created_at: IsoDateTime;
  /** Última edición según el dispositivo (se usa para resolver conflictos). */
  updated_at: IsoDateTime;
  /** Momento en que el servidor recibió el cambio (solo lo asigna Supabase). */
  server_updated_at?: IsoDateTime;
  deleted_at: IsoDateTime | null;
}

export type CategoryCode =
  | "alimentos"
  | "medicamentos"
  | "ropa"
  | "electrodomesticos"
  | "otros";

export interface Category extends Syncable {
  code: CategoryCode;
  name: string;
  sort_order: number;
  active: boolean;
}

export type TariffUnit = "lb" | "kg";

export interface Tariff extends Syncable {
  category_id: Uuid;
  unit: TariffUnit;
  price_per_unit: number;
  min_weight: number;
  max_weight: number | null;
  currency: string;
  effective_from: IsoDate;
  effective_to: IsoDate | null;
  active: boolean;
}

export interface Customer extends Syncable {
  first_name: string;
  last_name: string;
  phone: string | null;
  address: string | null;
  notes: string | null;
}

export interface Recipient extends Syncable {
  customer_id: Uuid;
  first_name: string;
  last_name: string;
  second_last_name: string | null;
  identity_card: string | null;
  phone_primary: string | null;
  phone_secondary: string | null;
  phones_extra: string[];
  address_line: string;
  province: string | null;
  municipality: string | null;
  reparto: string | null;
  address_reference: string | null;
  latitude: number | null;
  longitude: number | null;
  location_notes: string | null;
}

export type PackageStatus =
  | "draft"
  | "received"
  | "bagged"
  | "shipped"
  | "arrived"
  | "out_for_delivery"
  | "delivered"
  | "cancelled";

export interface Package extends Syncable {
  code: string;
  customer_id: Uuid;
  recipient_id: Uuid;
  description: string;
  total_weight_lb: number;
  status: PackageStatus;
  received_at: IsoDateTime;
  expected_ship_date: IsoDate | null;
  expected_delivery_date: IsoDate | null;
  shipped_at: IsoDateTime | null;
  delivered_at: IsoDateTime | null;
  notes: string | null;
  created_by: string | null;
  /** Campos añadidos en la migración Miami305 (opcionales para no romper datos viejos). */
  barcode?: string | null;
  declared_value?: number | null;
  observations?: string | null;
}

export interface PackageItem extends Syncable {
  package_id: Uuid;
  category_id: Uuid;
  description: string | null;
  weight_lb: number;
  declared_value: number | null;
}

export type PhotoKind = "package" | "label" | "other";

export interface PackagePhoto extends Syncable {
  package_id: Uuid;
  kind: PhotoKind;
  storage_path: string | null;
  local_path: string | null;
  caption: string | null;
  taken_at: IsoDateTime;
}

export type InvoiceStatus = "pending" | "partial" | "paid" | "cancelled";

export interface Invoice extends Syncable {
  package_id: Uuid;
  invoice_number: string;
  issued_at: IsoDateTime;
  reception_date: IsoDate;
  ship_date: IsoDate | null;
  total_weight_lb: number;
  subtotal_amount: number;
  total_amount: number;
  currency: string;
  notes: string | null;
  /** Campos añadidos en la migración Miami305 (opcionales para no romper datos viejos). */
  status?: InvoiceStatus;
  payment_method?: string | null;
  payment_reference?: string | null;
  paid_at?: IsoDateTime | null;
  discount_amount?: number;
  tax_amount?: number;
  cancelled_at?: IsoDateTime | null;
  cancellation_reason?: string | null;
}

export interface InvoiceLine extends Syncable {
  invoice_id: Uuid;
  category_id: Uuid;
  description: string | null;
  weight_lb: number;
  unit_price: number;
  line_total: number;
}

export type BagStatus = "open" | "sealed" | "in_transit" | "received" | "opened";

export interface Bag extends Syncable {
  code: string;
  status: BagStatus;
  destination: string;
  flight_date: IsoDate | null;
  sealed_at: IsoDateTime | null;
  arrived_at: IsoDateTime | null;
  total_weight_lb: number;
  notes: string | null;
  /** Campos añadidos en la migración Miami305 (opcionales para no romper datos viejos). */
  airline?: string | null;
  flight_number?: string | null;
  departure_at?: IsoDateTime | null;
  arrival_at?: IsoDateTime | null;
  max_weight_kg?: number;
  sealed_by?: Uuid | null;
  received_by?: Uuid | null;
}

export interface BagPackage extends Syncable {
  bag_id: Uuid;
  package_id: Uuid;
  assigned_at: IsoDateTime;
}

export type BagPhotoKind = "manifest" | "arrival" | "other";

export interface BagPhoto extends Syncable {
  bag_id: Uuid;
  kind: BagPhotoKind;
  storage_path: string | null;
  local_path: string | null;
  caption: string | null;
  taken_at: IsoDateTime;
}

export type DeliveryStatus = "pending" | "in_progress" | "delivered" | "failed";

export interface Delivery extends Syncable {
  package_id: Uuid;
  delivery_person: string | null;
  scheduled_date: IsoDate | null;
  reparto: string | null;
  delivered_at: IsoDateTime | null;
  status: DeliveryStatus;
  recipient_signature: string | null;
  notes: string | null;
  /** Campos añadidos en la migración Miami305 (opcionales para no romper datos viejos). */
  delivery_person_id?: Uuid | null;
  delivered_to?: string | null;
  attempts?: number;
  failure_reason?: string | null;
  delivered_by?: Uuid | null;
}

export interface DeliveryPhoto extends Syncable {
  delivery_id: Uuid;
  storage_path: string | null;
  local_path: string | null;
  taken_at: IsoDateTime;
  latitude: number | null;
  longitude: number | null;
  caption: string;
}

// =========================
// Miami305: personal, catálogos y módulos nuevos
// =========================

export type StaffRole = "admin" | "supervisor" | "empleado" | "holguin" | "mensajero" | "cliente";

export interface Staff extends Syncable {
  auth_user_id: string | null;
  full_name: string;
  email: string | null;
  role: StaffRole;
  extra_roles: StaffRole[];
  active: boolean;
}

export interface Province extends Syncable {
  code: string;
  name: string;
  shipping_cost_usd: number;
  active: boolean;
}

export interface Municipality extends Syncable {
  province_id: Uuid;
  code: string;
  name: string;
  active: boolean;
}

export interface ExchangeRate extends Syncable {
  source: string;
  rate_cup_per_usd: number;
  effective_at: IsoDateTime;
  active: boolean;
  notes: string | null;
}

export interface InvoicePayment extends Syncable {
  invoice_id: Uuid;
  amount: number;
  method: string | null;
  reference: string | null;
  paid_at: IsoDateTime;
  received_by: Uuid | null;
  notes: string | null;
}

export type RemittanceStatus =
  | "requested"
  | "paid"
  | "in_transit"
  | "out_for_delivery"
  | "delivered"
  | "cancelled";

export type DeliveryCurrency = "CUP" | "USD" | "MLC";

export interface Remittance extends Syncable {
  code: string;
  customer_id: Uuid;
  recipient_id: Uuid;
  amount_usd: number;
  fee_percent: number;
  fee_usd: number;
  total_usd: number;
  status: RemittanceStatus;
  payment_method: string | null;
  payment_reference: string | null;
  delivery_currency: DeliveryCurrency;
  exchange_rate: number | null;
  delivered_amount: number | null;
  requested_by: Uuid | null;
  confirmed_by: Uuid | null;
  delivered_by: Uuid | null;
  confirmed_at: IsoDateTime | null;
  delivered_at: IsoDateTime | null;
  delivery_photo_path: string | null;
  notes: string | null;
}

export type ComboUnit = "u" | "lb" | "kg" | "oz" | "l" | "ml" | "paquete";

export interface Combo extends Syncable {
  name: string;
  description: string | null;
  price_usd: number;
  photo_path: string | null;
  active: boolean;
  parent_combo_id: Uuid | null;
  created_by: Uuid | null;
}

export interface ComboItem extends Syncable {
  combo_id: Uuid;
  name: string;
  quantity: number;
  unit: ComboUnit;
  note: string | null;
  in_stock: boolean;
  purchased: boolean;
  purchase_price_usd: number | null;
  purchase_price_cup: number | null;
  purchased_by: Uuid | null;
  purchased_at: IsoDateTime | null;
}

export type ComboOrderStatus =
  | "requested"
  | "confirmed"
  | "purchasing"
  | "purchased"
  | "out_for_delivery"
  | "delivered"
  | "cancelled";

export interface ComboOrder extends Syncable {
  code: string;
  combo_id: Uuid;
  customer_id: Uuid;
  recipient_id: Uuid;
  price_usd: number;
  status: ComboOrderStatus;
  purchase_cost_usd: number;
  purchase_cost_cup: number;
  purchase_note: string | null;
  payment_method: string | null;
  payment_reference: string | null;
  requested_by: Uuid | null;
  confirmed_by: Uuid | null;
  purchased_by: Uuid | null;
  delivered_by: Uuid | null;
  confirmed_at: IsoDateTime | null;
  purchased_at: IsoDateTime | null;
  delivered_at: IsoDateTime | null;
  delivery_photo_path: string | null;
  partial_delivery_photo_path: string | null;
  delivery_note: string | null;
  is_custom: boolean;
  inherited_from_id: Uuid | null;
  pending_products: unknown[];
}

export type TrackingEventType =
  | "creacion"
  | "recibido"
  | "consolidado"
  | "en_transito"
  | "llegada_cuba"
  | "en_reparto"
  | "entregado"
  | "incidencia";

export interface TrackingEvent extends Syncable {
  package_id: Uuid;
  type: TrackingEventType;
  description: string | null;
  location: string | null;
  latitude: number | null;
  longitude: number | null;
  photo_path: string | null;
  created_by: Uuid | null;
  occurred_at: IsoDateTime;
}

export type NotificationType = "info" | "success" | "warning" | "danger";

export interface Notification extends Syncable {
  staff_id: Uuid | null;
  role: StaffRole | null;
  title: string;
  message: string;
  type: NotificationType;
  url: string | null;
  read_at: IsoDateTime | null;
  data: Record<string, unknown> | null;
}
