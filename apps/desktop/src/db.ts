import Dexie, { type Table } from "dexie";
import {
  SEED_CATEGORIES,
  SEED_MUNICIPALITIES,
  SEED_PROVINCES,
  SEED_TARIFFS,
  type Bag,
  type BagPackage,
  type BagPhoto,
  type Category,
  type Combo,
  type ComboItem,
  type ComboOrder,
  type Customer,
  type Delivery,
  type DeliveryPhoto,
  type ExchangeRate,
  type Invoice,
  type InvoiceLine,
  type Municipality,
  type OutboxEntry,
  type Package,
  type PackageItem,
  type PackagePhoto,
  type Province,
  type Recipient,
  type Remittance,
  type SyncOperation,
  type SyncableTable,
  type Tariff,
  type TrackingEvent,
  type Notification,
} from "@agencia/shared";

export interface MetaRow {
  key: string;
  value: string;
}

export interface LocalSyncConflict {
  id: string;
  entity: string;
  entityId: string;
  localPayload: unknown;
  remotePayload: unknown;
  detectedAt: string;
}

class AgenciaDB extends Dexie {
  customers!: Table<Customer, string>;
  recipients!: Table<Recipient, string>;
  packages!: Table<Package, string>;
  packageItems!: Table<PackageItem, string>;
  packagePhotos!: Table<PackagePhoto, string>;
  invoices!: Table<Invoice, string>;
  invoiceLines!: Table<InvoiceLine, string>;
  bags!: Table<Bag, string>;
  bagPackages!: Table<BagPackage, string>;
  bagPhotos!: Table<BagPhoto, string>;
  deliveries!: Table<Delivery, string>;
  deliveryPhotos!: Table<DeliveryPhoto, string>;
  categories!: Table<Category, string>;
  tariffs!: Table<Tariff, string>;
  provinces!: Table<Province, string>;
  municipalities!: Table<Municipality, string>;
  exchangeRates!: Table<ExchangeRate, string>;
  remittances!: Table<Remittance, string>;
  combos!: Table<Combo, string>;
  comboItems!: Table<ComboItem, string>;
  comboOrders!: Table<ComboOrder, string>;
  trackingEvents!: Table<TrackingEvent, string>;
  notifications!: Table<Notification, string>;
  outbox!: Table<OutboxEntry, string>;
  syncConflicts!: Table<LocalSyncConflict, string>;
  meta!: Table<MetaRow, string>;

  constructor() {
    super("agencia_envios");
    this.version(1).stores({
      customers: "id, last_name, phone, updated_at",
      recipients: "id, customer_id, last_name, municipality, reparto, updated_at",
      packages: "id, code, customer_id, recipient_id, status, received_at, updated_at",
      packageItems: "id, package_id, category_id",
      packagePhotos: "id, package_id",
      invoices: "id, package_id, invoice_number",
      invoiceLines: "id, invoice_id, category_id",
      bags: "id, code, status, flight_date, created_at",
      bagPackages: "id, bag_id, package_id",
      bagPhotos: "id, bag_id",
      deliveries: "id, package_id, reparto, status",
      deliveryPhotos: "id, delivery_id",
      categories: "id, code, sort_order",
      tariffs: "id, category_id",
      outbox: "id, entity, entityId, clientUpdatedAt",
      meta: "key",
    });

    // v2: registro local de conflictos detectados durante la sincronización.
    this.version(2).stores({
      syncConflicts: "id, entity, entityId, detectedAt",
    });

    // v3: catálogos de Miami305 y remesas.
    this.version(3).stores({
      provinces: "id, code, name, active",
      municipalities: "id, province_id, code, name, active",
      exchangeRates: "id, source, effective_at, active",
      remittances: "id, code, customer_id, recipient_id, status, created_at, updated_at",
    });

    // v4: combos.
    this.version(4).stores({
      combos: "id, name, active, parent_combo_id, created_at, updated_at",
      comboItems: "id, combo_id, name, purchased",
      comboOrders: "id, code, combo_id, customer_id, recipient_id, status, created_at, updated_at",
    });

    // v5: tracking.
    this.version(5).stores({
      trackingEvents: "id, package_id, type, occurred_at, created_at, updated_at",
    });

    // v6: notificaciones internas.
    this.version(6).stores({
      notifications: "id, staff_id, role, type, read_at, created_at, updated_at",
    });
  }
}

export const db = new AgenciaDB();

export async function initDb(): Promise<void> {
  const categoryCount = await db.categories.count();
  if (categoryCount === 0) {
    await db.categories.bulkPut(SEED_CATEGORIES);
  }
  const tariffCount = await db.tariffs.count();
  if (tariffCount === 0) {
    await db.tariffs.bulkPut(SEED_TARIFFS);
  }
  const provinceCount = await db.provinces.count();
  if (provinceCount === 0) {
    await db.provinces.bulkPut(SEED_PROVINCES);
  }
  const municipalityCount = await db.municipalities.count();
  if (municipalityCount === 0) {
    await db.municipalities.bulkPut(SEED_MUNICIPALITIES);
  }
}

export async function getMeta(key: string): Promise<string | null> {
  const row = await db.meta.get(key);
  return row?.value ?? null;
}

export async function setMeta(key: string, value: string): Promise<void> {
  await db.meta.put({ key, value });
}

let outboxCounter = 0;

/** Agrega un cambio a la cola de sincronización local. */
export async function logChange(
  entity: SyncableTable,
  entityId: string,
  operation: SyncOperation,
  payload: object,
  clientUpdatedAt: string,
): Promise<void> {
  outboxCounter += 1;
  const entry: OutboxEntry = {
    id: `${Date.now()}-${outboxCounter}-${Math.random().toString(36).slice(2, 8)}`,
    entity,
    entityId,
    operation,
    payload: payload as Record<string, unknown>,
    clientUpdatedAt,
    attempts: 0,
    lastError: null,
  };
  await db.outbox.add(entry);
}
