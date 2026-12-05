import { createClient, type SupabaseClient } from "@supabase/supabase-js";
import type { Table } from "dexie";
import {
  orderOutbox,
  resolveConflict,
  SYNCABLE_TABLES,
  type SyncableTable,
} from "@agencia/shared";
import { db, getMeta, logChange, setMeta } from "../db";

export interface SyncResult {
  pushed: number;
  pulled: number;
  conflicts: number;
  errors: string[];
  finishedAt: string;
}

interface RemoteRow {
  id: string;
  updated_at: string;
  server_updated_at: string;
  deleted_at: string | null;
  local_path?: string | null;
  [key: string]: unknown;
}

const PHOTO_TABLES = new Set<SyncableTable>(["package_photos", "bag_photos", "delivery_photos"]);
const SKIP_TABLES = new Set<SyncableTable>(["app_settings"]);
const PAGE_SIZE = 500;

async function loadConfig(): Promise<{ url: string; key: string; deviceId: string }> {
  const url = (await getMeta("supabaseUrl"))?.trim();
  const key = (await getMeta("supabaseKey"))?.trim();
  if (!url || !key) {
    throw new Error("Configura la URL y la clave pública (anon) de Supabase en Ajustes.");
  }
  let deviceId = await getMeta("deviceId");
  if (!deviceId) {
    deviceId = crypto.randomUUID();
    await setMeta("deviceId", deviceId);
  }
  return { url, key, deviceId };
}

function sanitizePayload(entry: { entity: SyncableTable; entityId: string; operation: string; payload: Record<string, unknown>; clientUpdatedAt: string }) {
  const payload: Record<string, unknown> = { ...entry.payload };
  delete payload.server_updated_at;
  if (PHOTO_TABLES.has(entry.entity)) delete payload.local_path;
  payload.id = entry.entityId;
  payload.updated_at = entry.clientUpdatedAt;
  return payload;
}

function laterIso(current: string, candidate: string): string {
  const a = Date.parse(current);
  const b = Date.parse(candidate);
  if (Number.isNaN(b)) return current;
  if (Number.isNaN(a)) return candidate;
  return b > a ? candidate : current;
}

async function pushOutbox(client: SupabaseClient, result: SyncResult): Promise<void> {
  const entries = orderOutbox(await db.outbox.toArray());
  for (const entry of entries) {
    if (SKIP_TABLES.has(entry.entity)) {
      await db.outbox.delete(entry.id);
      continue;
    }

    try {
      if (entry.operation === "delete") {
        const { error } = await client
          .from(entry.entity)
          .update({ deleted_at: entry.clientUpdatedAt, updated_at: entry.clientUpdatedAt })
          .eq("id", entry.entityId);
        if (error) throw new Error(error.message);
      } else {
        const { error } = await client
          .from(entry.entity)
          .upsert(sanitizePayload(entry), { onConflict: "id" });
        if (error) throw new Error(error.message);
      }
      await db.outbox.delete(entry.id);
      result.pushed += 1;
    } catch (error) {
      const message = error instanceof Error ? error.message : String(error);
      await db.outbox.update(entry.id, {
        attempts: entry.attempts + 1,
        lastError: message,
      });
      result.errors.push(`${entry.entity} (${entry.operation}): ${message}`);
      // Si falla un padre, los hijos fallarían por claves foráneas: detener aquí.
      break;
    }
  }
}

async function enqueueLocal(tableName: SyncableTable, local: RemoteRow): Promise<void> {
  const existing = await db.outbox
    .where("entityId")
    .equals(local.id)
    .filter((entry) => entry.entity === tableName)
    .first();
  if (existing) return;
  await logChange(tableName, local.id, "update", local, String(local.updated_at));
}

async function recordConflict(tableName: SyncableTable, remote: RemoteRow, local: RemoteRow): Promise<void> {
  const localPayload = { ...local };
  if (PHOTO_TABLES.has(tableName)) localPayload.local_path = null;
  try {
    await db.syncConflicts.add({
      id: crypto.randomUUID(),
      entity: tableName,
      entityId: remote.id,
      localPayload,
      remotePayload: remote,
      detectedAt: new Date().toISOString(),
    });
  } catch (error) {
    console.warn("No se pudo registrar el conflicto local", error);
  }
}

async function applyRemote(
  tableName: SyncableTable,
  table: Table<RemoteRow, string>,
  remote: RemoteRow,
  result: SyncResult,
): Promise<void> {
  const local = await table.get(remote.id);
  if (!local) {
    await table.put(remote);
    result.pulled += 1;
    return;
  }

  const winner = resolveConflict(String(local.updated_at), String(remote.updated_at));
  if (winner === "local") {
    // El cambio local es más reciente: no se pisa y se vuelve a encolar para subirlo.
    result.conflicts += 1;
    await enqueueLocal(tableName, local);
    await recordConflict(tableName, remote, local);
    return;
  }

  const merged: RemoteRow = { ...remote };
  if (PHOTO_TABLES.has(tableName) && local.local_path && !merged.local_path) {
    merged.local_path = local.local_path;
  }
  await table.put(merged);
  result.pulled += 1;
}

async function pullTable(
  client: SupabaseClient,
  tableName: SyncableTable,
  lastPullAt: string,
  result: SyncResult,
): Promise<string> {
  if (SKIP_TABLES.has(tableName)) return lastPullAt;

  const table = db.table<RemoteRow, string>(tableName);
  let cursor = lastPullAt;
  let maxServer = lastPullAt;
  let hasMore = true;

  while (hasMore) {
    const { data, error } = await client
      .from(tableName)
      .select("*")
      .gt("server_updated_at", cursor)
      .order("server_updated_at", { ascending: true })
      .limit(PAGE_SIZE);

    if (error) {
      result.errors.push(`${tableName}: ${error.message}`);
      return maxServer;
    }

    const rows = (data ?? []) as RemoteRow[];
    if (rows.length === 0) break;

    for (const row of rows) {
      await applyRemote(tableName, table, row, result);
      cursor = laterIso(cursor, row.server_updated_at);
      maxServer = laterIso(maxServer, row.server_updated_at);
    }

    hasMore = rows.length === PAGE_SIZE;
  }

  return maxServer;
}

async function touchDevice(client: SupabaseClient, deviceId: string, result: SyncResult): Promise<void> {
  const now = new Date().toISOString();
  const { error } = await client.from("sync_devices").upsert(
    {
      device_id: deviceId,
      platform: "desktop",
      last_pull_at: now,
      last_push_at: now,
      app_version: "0.1.0",
      updated_at: now,
    },
    { onConflict: "device_id" },
  );
  if (error) result.errors.push(`sync_devices: ${error.message}`);
}

/**
 * Sincroniza en dos pasos:
 * 1. Sube los cambios pendientes de la cola local.
 * 2. Baja los registros que el servidor recibió después del último pull.
 *
 * Resolución de conflictos: gana el `updated_at` más reciente; si empatan, gana el servidor.
 */
export async function syncNow(): Promise<SyncResult> {
  const result: SyncResult = {
    pushed: 0,
    pulled: 0,
    conflicts: 0,
    errors: [],
    finishedAt: "",
  };

  const { url, key, deviceId } = await loadConfig();
  const client = createClient(url, key, { auth: { persistSession: false } });

  await pushOutbox(client, result);

  const lastPullAt = (await getMeta("lastPullAt")) ?? new Date(0).toISOString();
  let maxServer = lastPullAt;
  for (const tableName of SYNCABLE_TABLES) {
    const tableMax = await pullTable(client, tableName, lastPullAt, result);
    maxServer = laterIso(maxServer, tableMax);
  }
  await setMeta("lastPullAt", maxServer);

  const finishedAt = new Date().toISOString();
  await setMeta("lastSyncAt", finishedAt);
  result.finishedAt = finishedAt;

  await touchDevice(client, deviceId, result);
  return result;
}
