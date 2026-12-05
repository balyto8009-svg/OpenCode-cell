package com.agencia.envios.data.sync

import com.agencia.envios.data.local.BagEntity
import com.agencia.envios.data.local.DeliveryEntity
import com.agencia.envios.data.local.DeliveryPhotoEntity
import com.agencia.envios.data.local.PackageEntity
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Payloads que se envían a Supabase.
 * Nunca se envía `server_updated_at` (lo asigna el servidor) ni `local_path`
 * de las fotos (las imágenes todavía no se suben a Storage).
 */
object JsonPayloads {
    fun packagePayload(item: PackageEntity): JsonObject = buildJsonObject {
        put("id", item.id)
        put("code", item.code)
        put("customer_id", item.customer_id)
        put("recipient_id", item.recipient_id)
        put("description", item.description)
        put("total_weight_lb", item.total_weight_lb)
        put("status", item.status)
        put("received_at", item.received_at)
        putNullable("expected_ship_date", item.expected_ship_date)
        putNullable("expected_delivery_date", item.expected_delivery_date)
        putNullable("shipped_at", item.shipped_at)
        putNullable("delivered_at", item.delivered_at)
        putNullable("notes", item.notes)
        putNullable("created_by", item.created_by)
        put("created_at", item.created_at)
        put("updated_at", item.updated_at)
        putNullable("deleted_at", item.deleted_at)
    }

    fun deliveryPayload(item: DeliveryEntity): JsonObject = buildJsonObject {
        put("id", item.id)
        put("package_id", item.package_id)
        putNullable("delivery_person", item.delivery_person)
        putNullable("scheduled_date", item.scheduled_date)
        putNullable("reparto", item.reparto)
        putNullable("delivered_at", item.delivered_at)
        put("status", item.status)
        putNullable("recipient_signature", item.recipient_signature)
        putNullable("notes", item.notes)
        put("created_at", item.created_at)
        put("updated_at", item.updated_at)
        putNullable("deleted_at", item.deleted_at)
    }

    fun deliveryPhotoPayload(item: DeliveryPhotoEntity): JsonObject = buildJsonObject {
        put("id", item.id)
        put("delivery_id", item.delivery_id)
        putNullable("storage_path", item.storage_path)
        put("taken_at", item.taken_at)
        putNullable("latitude", item.latitude)
        putNullable("longitude", item.longitude)
        put("caption", item.caption)
        put("created_at", item.created_at)
        put("updated_at", item.updated_at)
        putNullable("deleted_at", item.deleted_at)
    }

    fun bagPayload(item: BagEntity): JsonObject = buildJsonObject {
        put("id", item.id)
        put("code", item.code)
        put("status", item.status)
        put("destination", item.destination)
        putNullable("flight_date", item.flight_date)
        putNullable("sealed_at", item.sealed_at)
        putNullable("arrived_at", item.arrived_at)
        put("total_weight_lb", item.total_weight_lb)
        putNullable("notes", item.notes)
        put("created_at", item.created_at)
        put("updated_at", item.updated_at)
        putNullable("deleted_at", item.deleted_at)
    }
}

private fun JsonObjectBuilder.putNullable(key: String, value: String?) {
    if (value == null) put(key, JsonNull) else put(key, value)
}

private fun JsonObjectBuilder.putNullable(key: String, value: Double?) {
    if (value == null) put(key, JsonNull) else put(key, value)
}
