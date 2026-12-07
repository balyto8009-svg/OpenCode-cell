// Contrato de sincronización offline compartido por escritorio y Android.
// Estrategia: cola local (outbox) + pull incremental + resolución last-write-wins.

import type { IsoDateTime, Uuid } from "./types.ts";

export const SYNCABLE_TABLES = [
  "app_settings",
  "categories",
  "tariffs",
  "provinces",
  "municipalities",
  "exchange_rates",
  "customers",
  "recipients",
  "packages",
  "package_items",
  "package_photos",
  "invoices",
  "invoice_lines",
  "bags",
  "bag_packages",
  "bag_photos",
  "deliveries",
  "delivery_photos",
  "remittances",
  "combos",
  "combo_items",
  "combo_orders",
  "tracking_events",
  "notifications",
] as const;

export type SyncableTable = (typeof SYNCABLE_TABLES)[number];

export type SyncOperation = "insert" | "update" | "delete";

/** Un cambio pendiente guardado en la cola local. */
export interface OutboxEntry {
  id: Uuid;
  entity: SyncableTable;
  entityId: Uuid;
  operation: SyncOperation;
  /** Solo los campos modificados (o el registro completo en un insert). */
  payload: Record<string, unknown>;
  clientUpdatedAt: IsoDateTime;
  attempts: number;
  lastError: string | null;
}

/** Registro mínimo que devuelve el servidor en un pull. */
export interface RemoteRecord {
  id: Uuid;
  updated_at: IsoDateTime;
  server_updated_at: IsoDateTime;
  deleted_at: IsoDateTime | null;
}

export type ConflictWinner = "local" | "remote" | "equal";

/**
 * Last-write-wins por `updated_at`. Si empatan, gana el servidor para que
 * todos los dispositivos converjan al mismo valor.
 */
export function resolveConflict(localUpdatedAt: IsoDateTime, remoteUpdatedAt: IsoDateTime): ConflictWinner {
  const local = Date.parse(localUpdatedAt);
  const remote = Date.parse(remoteUpdatedAt);
  if (Number.isNaN(local) || Number.isNaN(remote)) return "remote";
  if (local > remote) return "local";
  if (local < remote) return "remote";
  return "equal";
}

/** Un registro remoto debe aplicarse si el servidor lo recibió después del último pull. */
export function shouldPull(remote: RemoteRecord, lastPullAt: IsoDateTime): boolean {
  return Date.parse(remote.server_updated_at) > Date.parse(lastPullAt);
}

/** Un borrado lógico se propaga como update de `deleted_at`. */
export function toDeletePatch(now: IsoDateTime): { deleted_at: IsoDateTime; updated_at: IsoDateTime } {
  return { deleted_at: now, updated_at: now };
}

/**
 * Agrupa los cambios del outbox para enviarlos en lote.
 * El orden importa: padres antes que hijos (p. ej. customers antes que recipients).
 */
export const SYNC_ORDER: SyncableTable[] = [
  "app_settings",
  "categories",
  "tariffs",
  "provinces",
  "municipalities",
  "exchange_rates",
  "customers",
  "recipients",
  "packages",
  "package_items",
  "package_photos",
  "invoices",
  "invoice_lines",
  "bags",
  "bag_packages",
  "bag_photos",
  "deliveries",
  "delivery_photos",
  "remittances",
  "combos",
  "combo_items",
  "combo_orders",
  "tracking_events",
  "notifications",
];

export function orderOutbox(entries: OutboxEntry[]): OutboxEntry[] {
  return [...entries].sort((a, b) => {
    const order = SYNC_ORDER.indexOf(a.entity) - SYNC_ORDER.indexOf(b.entity);
    if (order !== 0) return order;
    return Date.parse(a.clientUpdatedAt) - Date.parse(b.clientUpdatedAt);
  });
}
