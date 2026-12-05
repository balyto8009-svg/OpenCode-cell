package com.agencia.envios.data.sync

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import com.agencia.envios.data.local.AgenciaDatabase
import com.agencia.envios.data.local.OutboxEntity
import com.agencia.envios.data.local.SyncConflictEntity
import com.agencia.envios.data.prefs.SettingsRepository
import com.agencia.envios.util.nowIso
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

data class SyncResult(
    val pushed: Int = 0,
    val pulled: Int = 0,
    val conflicts: Int = 0,
    val errors: List<String> = emptyList(),
    val finishedAt: String = nowIso(),
) {
    val summary: String
        get() = when {
            errors.isNotEmpty() -> "Sincronización con errores: ${errors.first()}"
            pushed == 0 && pulled == 0 && conflicts == 0 -> "Sin cambios pendientes."
            else -> "Sincronizado: $pushed subidos, $pulled bajados, $conflicts conflictos."
        }
}

/**
 * Motor de sincronización offline.
 *
 * 1. Push: sube el outbox en orden de dependencias.
 * 2. Pull: baja filas con `server_updated_at` mayor al último checkpoint.
 * 3. Conflicto: gana el `updated_at` más reciente; si empatan, gana el servidor.
 */
class SyncManager(
    private val context: Context,
    private val database: AgenciaDatabase,
    private val settingsRepository: SettingsRepository,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private class Accumulator {
        var pushed = 0
        var pulled = 0
        var conflicts = 0
        val errors = mutableListOf<String>()
    }

    suspend fun sync(): SyncResult = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val accumulator = Accumulator()
            try {
                val settings = settingsRepository.settings.first()
                if (!settings.isConfigured) {
                    return@withLock SyncResult(
                        errors = listOf("Configura la URL y la clave pública (anon) de Supabase en Ajustes."),
                    )
                }

                val deviceId = settingsRepository.ensureDeviceId()
                val client = createSupabaseClient(settings.supabaseUrl, settings.supabaseKey) {
                    install(Postgrest)
                }

                pushOutbox(client, accumulator)
                val newCheckpoint = pullTables(client, settings.lastPullAt, accumulator)
                touchDevice(client, deviceId, accumulator)

                val finishedAt = nowIso()
                val result = SyncResult(
                    pushed = accumulator.pushed,
                    pulled = accumulator.pulled,
                    conflicts = accumulator.conflicts,
                    errors = accumulator.errors,
                    finishedAt = finishedAt,
                )
                if (result.errors.isEmpty()) {
                    settingsRepository.saveLastPullAt(newCheckpoint)
                }
                settingsRepository.saveLastSync(finishedAt, result.summary)
                result
            } catch (error: Exception) {
                Log.e(TAG, "Error de sincronización", error)
                SyncResult(
                    pushed = accumulator.pushed,
                    pulled = accumulator.pulled,
                    conflicts = accumulator.conflicts,
                    errors = accumulator.errors + (error.message ?: error.javaClass.simpleName),
                )
            }
        }
    }

    private suspend fun pushOutbox(
        client: io.github.jan.supabase.SupabaseClient,
        accumulator: Accumulator,
    ) {
        val entries = database.outboxDao().all().sortedWith(
            compareBy({ syncOrderOf(it.entity) }, { it.clientUpdatedAt }),
        )

        for (entry in entries) {
            if (entry.entity !in SYNC_ORDER) {
                database.outboxDao().delete(entry.id)
                continue
            }

            try {
                val payload = buildPushPayload(entry)
                if (entry.operation == "delete") {
                    client.from(entry.entity).update(
                        {
                            set("deleted_at", entry.clientUpdatedAt)
                            set("updated_at", entry.clientUpdatedAt)
                        },
                        {
                            filter { eq("id", entry.entityId) }
                        },
                    )
                } else {
                    client.from(entry.entity).upsert(payload) {
                        onConflict = "id"
                    }
                }
                database.outboxDao().delete(entry.id)
                accumulator.pushed += 1
            } catch (error: Exception) {
                val message = error.message ?: error.javaClass.simpleName
                database.outboxDao().updateError(
                    id = entry.id,
                    attempts = entry.attempts + 1,
                    error = message,
                )
                accumulator.errors += "${entry.entity}: $message"
                // Si falla un padre, los hijos fallarían por claves foráneas.
                break
            }
        }
    }

    private fun buildPushPayload(entry: OutboxEntity): JsonObject {
        val base = runCatching {
            json.parseToJsonElement(entry.payload).jsonObject.toMutableMap()
        }.getOrElse { mutableMapOf() }

        base.remove("server_updated_at")
        if (entry.entity in PHOTO_TABLES) base.remove("local_path")
        base["id"] = JsonPrimitive(entry.entityId)
        base["updated_at"] = JsonPrimitive(entry.clientUpdatedAt)
        return JsonObject(base)
    }

    private suspend fun pullTables(
        client: io.github.jan.supabase.SupabaseClient,
        lastPullAt: String,
        accumulator: Accumulator,
    ): String {
        var maxServer = lastPullAt

        for (table in ANDROID_SYNC_TABLES) {
            var cursor = lastPullAt
            var hasMore = true
            while (hasMore) {
                try {
                    val response = client.from(table).select {
                        filter {
                            gt("server_updated_at", cursor)
                        }
                        order("server_updated_at", Order.ASCENDING)
                        limit(PAGE_SIZE.toLong())
                    }
                    val rows = json.decodeFromString<List<JsonObject>>(response.data)
                    if (rows.isEmpty()) {
                        hasMore = false
                        continue
                    }

                    for (row in rows) {
                        applyRemoteRow(table, row, accumulator)
                        cursor = laterIso(cursor, row["server_updated_at"]?.jsonPrimitive?.contentOrNull)
                        maxServer = laterIso(maxServer, cursor)
                    }
                    hasMore = rows.size == PAGE_SIZE
                } catch (error: Exception) {
                    val message = error.message ?: error.javaClass.simpleName
                    accumulator.errors += "$table: $message"
                    hasMore = false
                }
            }
        }
        return maxServer
    }

    private suspend fun applyRemoteRow(
        table: String,
        remote: JsonObject,
        accumulator: Accumulator,
    ) {
        val id = remote["id"]?.jsonPrimitive?.contentOrNull ?: return
        val remoteUpdated = remote["updated_at"]?.jsonPrimitive?.contentOrNull ?: return
        val localUpdated = localUpdatedAt(table, id)

        if (localUpdated != null && isLocalNewer(localUpdated, remoteUpdated)) {
            accumulator.conflicts += 1
            val local = readLocalRow(table, id)
            if (local != null) {
                enqueueLocalRow(table, id, localUpdated, local)
                database.syncConflictDao().insert(
                    SyncConflictEntity(
                        id = UUID.randomUUID().toString(),
                        entity = table,
                        entityId = id,
                        localPayload = local.toString(),
                        remotePayload = remote.toString(),
                        detectedAt = nowIso(),
                    ),
                )
            }
            return
        }

        try {
            insertRemoteRow(table, remote)
            database.outboxDao().deleteForEntity(table, id)
            accumulator.pulled += 1
        } catch (error: Exception) {
            val message = error.message ?: error.javaClass.simpleName
            accumulator.errors += "$table ($id): $message"
        }
    }

    private fun insertRemoteRow(table: String, remote: JsonObject) {
        val db = database.openHelper.writableDatabase
        val values = ContentValues()

        remote.forEach { (key, element) ->
            when (element) {
                is JsonNull -> values.putNull(key)
                is JsonPrimitive -> {
                    val booleanValue = element.booleanOrNull
                    val longValue = element.longOrNull
                    val doubleValue = element.doubleOrNull
                    when {
                        element.isString -> values.put(key, element.content)
                        booleanValue != null -> values.put(key, if (booleanValue) 1 else 0)
                        longValue != null -> values.put(key, longValue)
                        doubleValue != null -> values.put(key, doubleValue)
                        else -> values.put(key, element.content)
                    }
                }
                is JsonArray -> values.put(key, element.toString())
                is JsonObject -> values.put(key, element.toString())
            }
        }

        if (table in PHOTO_TABLES) {
            // La ruta local de otro dispositivo no sirve en este teléfono.
            val existing = localPathOf(table, remote["id"]?.jsonPrimitive?.contentOrNull)
            if (!existing.isNullOrBlank()) {
                values.put("local_path", existing)
            } else {
                values.putNull("local_path")
            }
        }

        db.insert(table, SQLiteDatabase.CONFLICT_REPLACE, values)
    }

    private suspend fun enqueueLocalRow(
        table: String,
        id: String,
        updatedAt: String,
        payload: JsonObject,
    ) {
        if (database.outboxDao().find(table, id) != null) return
        database.outboxDao().insert(
            OutboxEntity(
                id = UUID.randomUUID().toString(),
                entity = table,
                entityId = id,
                operation = "update",
                payload = payload.toString(),
                clientUpdatedAt = updatedAt,
            ),
        )
    }

    private fun localUpdatedAt(table: String, id: String): String? {
        val db = database.openHelper.writableDatabase
        return db.query("SELECT updated_at FROM \"$table\" WHERE id = ?", arrayOf(id)).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }

    private fun localPathOf(table: String, id: String?): String? {
        if (id == null) return null
        val db = database.openHelper.writableDatabase
        return db.query("SELECT local_path FROM \"$table\" WHERE id = ?", arrayOf(id)).use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
        }
    }

    private fun readLocalRow(table: String, id: String): JsonObject? {
        val db = database.openHelper.writableDatabase
        return db.query("SELECT * FROM \"$table\" WHERE id = ?", arrayOf(id)).use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            cursorToJson(cursor)
        }
    }

    private fun cursorToJson(cursor: Cursor): JsonObject = buildJsonObject {
        for (index in 0 until cursor.columnCount) {
            val name = cursor.getColumnName(index)
            when (cursor.getType(index)) {
                Cursor.FIELD_TYPE_NULL -> put(name, JsonNull)
                Cursor.FIELD_TYPE_INTEGER -> {
                    if (name in BOOLEAN_COLUMNS) {
                        put(name, cursor.getInt(index) != 0)
                    } else {
                        put(name, cursor.getLong(index))
                    }
                }
                Cursor.FIELD_TYPE_FLOAT -> put(name, cursor.getDouble(index))
                Cursor.FIELD_TYPE_STRING -> {
                    val value = cursor.getString(index)
                    if (name == "phones_extra") {
                        val array = runCatching {
                            json.parseToJsonElement(value) as? JsonArray
                        }.getOrNull()
                        put(name, array ?: JsonArray(emptyList()))
                    } else {
                        put(name, value)
                    }
                }
                else -> put(name, cursor.getString(index))
            }
        }
    }

    private suspend fun touchDevice(
        client: io.github.jan.supabase.SupabaseClient,
        deviceId: String,
        accumulator: Accumulator,
    ) {
        val now = nowIso()
        try {
            val payload = buildJsonObject {
                put("device_id", deviceId)
                put("platform", "android")
                put("last_pull_at", now)
                put("last_push_at", now)
                put("app_version", APP_VERSION)
                put("updated_at", now)
            }
            client.from("sync_devices").upsert(payload) {
                onConflict = "device_id"
            }
        } catch (error: Exception) {
            accumulator.errors += "sync_devices: ${error.message ?: error.javaClass.simpleName}"
        }
    }

    private fun isLocalNewer(local: String, remote: String): Boolean {
        return runCatching { Instant.parse(local) > Instant.parse(remote) }.getOrDefault(false)
    }

    private fun laterIso(current: String, candidate: String?): String {
        if (candidate.isNullOrBlank()) return current
        return runCatching {
            if (Instant.parse(candidate) > Instant.parse(current)) candidate else current
        }.getOrDefault(current)
    }

    companion object {
        private const val TAG = "SyncManager"
        private const val PAGE_SIZE = 500
        private const val APP_VERSION = "0.1.0"
        private val syncMutex = Mutex()
    }
}
