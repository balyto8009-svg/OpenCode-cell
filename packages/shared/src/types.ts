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
