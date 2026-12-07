package com.agencia.envios.data.sync

import com.agencia.envios.data.local.BagEntity
import com.agencia.envios.data.local.ComboEntity
import com.agencia.envios.data.local.ComboItemEntity
import com.agencia.envios.data.local.ComboOrderEntity
import com.agencia.envios.data.local.DeliveryEntity
import com.agencia.envios.data.local.DeliveryPhotoEntity
import com.agencia.envios.data.local.NotificationEntity
import com.agencia.envios.data.local.PackageEntity
import com.agencia.envios.data.local.RemittanceEntity
import com.agencia.envios.data.local.TrackingEventEntity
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

    fun remittancePayload(item: RemittanceEntity): JsonObject = buildJsonObject {
        put("id", item.id)
        put("code", item.code)
        put("customer_id", item.customer_id)
        put("recipient_id", item.recipient_id)
        put("amount_usd", item.amount_usd)
        putNullable("exchange_rate_id", item.exchange_rate_id)
        put("exchange_rate_cup_per_usd", item.exchange_rate_cup_per_usd)
        put("amount_cup", item.amount_cup)
        put("fee_usd", item.fee_usd)
        put("total_usd", item.total_usd)
        put("delivered_cup", item.delivered_cup)
        put("status", item.status)
        putNullable("payment_method", item.payment_method)
        putNullable("delivered_at", item.delivered_at)
        putNullable("delivered_by", item.delivered_by)
        putNullable("notes", item.notes)
        put("created_at", item.created_at)
        put("updated_at", item.updated_at)
        putNullable("deleted_at", item.deleted_at)
    }

    fun comboPayload(item: ComboEntity): JsonObject = buildJsonObject {
        put("id", item.id)
        put("name", item.name)
        putNullable("description", item.description)
        put("sell_price_usd", item.sell_price_usd)
        put("cost_price_usd", item.cost_price_usd)
        putNullable("image_path", item.image_path)
        put("active", item.active)
        putNullable("parent_combo_id", item.parent_combo_id)
        put("created_at", item.created_at)
        put("updated_at", item.updated_at)
        putNullable("deleted_at", item.deleted_at)
    }

    fun comboItemPayload(item: ComboItemEntity): JsonObject = buildJsonObject {
        put("id", item.id)
        put("combo_id", item.combo_id)
        put("name", item.name)
        put("quantity", item.quantity)
        put("sort_order", item.sort_order)
        put("purchased", item.purchased)
        putNullable("notes", item.notes)
        put("created_at", item.created_at)
        put("updated_at", item.updated_at)
        putNullable("deleted_at", item.deleted_at)
    }

    fun comboOrderPayload(item: ComboOrderEntity): JsonObject = buildJsonObject {
        put("id", item.id)
        put("code", item.code)
        put("combo_id", item.combo_id)
        put("customer_id", item.customer_id)
        put("recipient_id", item.recipient_id)
        put("status", item.status)
        put("quantity", item.quantity)
        put("price_usd", item.price_usd)
        put("actual_cost_usd", item.actual_cost_usd)
        putNullable("notes", item.notes)
        putNullable("purchased_at", item.purchased_at)
        putNullable("delivered_at", item.delivered_at)
        put("created_at", item.created_at)
        put("updated_at", item.updated_at)
        putNullable("deleted_at", item.deleted_at)
    }

    fun trackingEventPayload(item: TrackingEventEntity): JsonObject = buildJsonObject {
        put("id", item.id)
        put("package_id", item.package_id)
        put("type", item.type)
        putNullable("description", item.description)
        putNullable("location", item.location)
        putNullable("latitude", item.latitude)
        putNullable("longitude", item.longitude)
        putNullable("photo_path", item.photo_path)
        putNullable("created_by", item.created_by)
        put("occurred_at", item.occurred_at)
        put("created_at", item.created_at)
        put("updated_at", item.updated_at)
        putNullable("deleted_at", item.deleted_at)
    }

    fun notificationPayload(item: NotificationEntity): JsonObject = buildJsonObject {
        put("id", item.id)
        putNullable("staff_id", item.staff_id)
        putNullable("role", item.role)
        put("title", item.title)
        put("message", item.message)
        put("type", item.type)
        putNullable("url", item.url)
        putNullable("read_at", item.read_at)
        putNullable("data", item.data)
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

private fun JsonObjectBuilder.putNullable(key: String, value: Int?) {
    if (value == null) put(key, JsonNull) else put(key, value)
}

private fun JsonObjectBuilder.putNullable(key: String, value: Boolean?) {
    if (value == null) put(key, JsonNull) else put(key, value)
}
