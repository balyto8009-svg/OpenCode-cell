package com.agencia.envios.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Entidades Room que replican las tablas de Supabase.
 *
 * `updated_at` lo controla el dispositivo y se usa para resolver conflictos (LWW).
 * `server_updated_at` lo asigna Supabase y se usa para el pull incremental.
 */

@Entity(tableName = "customers", indices = [Index("last_name"), Index("phone")])
data class CustomerEntity(
    @PrimaryKey val id: String,
    val first_name: String,
    val last_name: String,
    val phone: String?,
    val address: String?,
    val notes: String?,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(
    tableName = "recipients",
    indices = [Index("customer_id"), Index("reparto"), Index("municipality")],
)
data class RecipientEntity(
    @PrimaryKey val id: String,
    val customer_id: String,
    val first_name: String,
    val last_name: String,
    val second_last_name: String?,
    val identity_card: String?,
    val phone_primary: String?,
    val phone_secondary: String?,
    val phones_extra: List<String>,
    val address_line: String,
    val province: String?,
    val municipality: String?,
    val reparto: String?,
    val address_reference: String?,
    val latitude: Double?,
    val longitude: Double?,
    val location_notes: String?,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(
    tableName = "packages",
    indices = [Index("code"), Index("customer_id"), Index("recipient_id"), Index("status")],
)
data class PackageEntity(
    @PrimaryKey val id: String,
    val code: String,
    val customer_id: String,
    val recipient_id: String,
    val description: String,
    val total_weight_lb: Double,
    val status: String,
    val received_at: String,
    val expected_ship_date: String?,
    val expected_delivery_date: String?,
    val shipped_at: String?,
    val delivered_at: String?,
    val notes: String?,
    val created_by: String?,
    val barcode: String? = null,
    val declared_value: Double? = null,
    val observations: String? = null,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(tableName = "package_items", indices = [Index("package_id"), Index("category_id")])
data class PackageItemEntity(
    @PrimaryKey val id: String,
    val package_id: String,
    val category_id: String,
    val description: String?,
    val weight_lb: Double,
    val declared_value: Double?,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(tableName = "package_photos", indices = [Index("package_id")])
data class PackagePhotoEntity(
    @PrimaryKey val id: String,
    val package_id: String,
    val kind: String,
    val storage_path: String?,
    val local_path: String?,
    val caption: String?,
    val taken_at: String,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(tableName = "invoices", indices = [Index("package_id"), Index("invoice_number")])
data class InvoiceEntity(
    @PrimaryKey val id: String,
    val package_id: String,
    val invoice_number: String,
    val issued_at: String,
    val reception_date: String,
    val ship_date: String?,
    val total_weight_lb: Double,
    val subtotal_amount: Double,
    val total_amount: Double,
    val currency: String,
    val notes: String?,
    val status: String = "pending",
    val payment_method: String? = null,
    val payment_reference: String? = null,
    val paid_at: String? = null,
    val discount_amount: Double = 0.0,
    val tax_amount: Double = 0.0,
    val cancelled_at: String? = null,
    val cancellation_reason: String? = null,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(tableName = "invoice_lines", indices = [Index("invoice_id"), Index("category_id")])
data class InvoiceLineEntity(
    @PrimaryKey val id: String,
    val invoice_id: String,
    val category_id: String,
    val description: String?,
    val weight_lb: Double,
    val unit_price: Double,
    val line_total: Double,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(tableName = "bags", indices = [Index("code"), Index("status")])
data class BagEntity(
    @PrimaryKey val id: String,
    val code: String,
    val status: String,
    val destination: String,
    val flight_date: String?,
    val sealed_at: String?,
    val arrived_at: String?,
    val total_weight_lb: Double,
    val notes: String?,
    val airline: String? = null,
    val flight_number: String? = null,
    val departure_at: String? = null,
    val arrival_at: String? = null,
    val max_weight_kg: Double = 50.0,
    val sealed_by: String? = null,
    val received_by: String? = null,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(tableName = "bag_packages", indices = [Index("bag_id"), Index("package_id")])
data class BagPackageEntity(
    @PrimaryKey val id: String,
    val bag_id: String,
    val package_id: String,
    val assigned_at: String,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(tableName = "bag_photos", indices = [Index("bag_id")])
data class BagPhotoEntity(
    @PrimaryKey val id: String,
    val bag_id: String,
    val kind: String,
    val storage_path: String?,
    val local_path: String?,
    val caption: String?,
    val taken_at: String,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(tableName = "deliveries", indices = [Index("package_id"), Index("reparto"), Index("status")])
data class DeliveryEntity(
    @PrimaryKey val id: String,
    val package_id: String,
    val delivery_person: String?,
    val scheduled_date: String?,
    val reparto: String?,
    val delivered_at: String?,
    val status: String,
    val recipient_signature: String?,
    val notes: String?,
    val delivery_person_id: String? = null,
    val delivered_to: String? = null,
    val attempts: Int = 0,
    val failure_reason: String? = null,
    val delivered_by: String? = null,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(tableName = "delivery_photos", indices = [Index("delivery_id")])
data class DeliveryPhotoEntity(
    @PrimaryKey val id: String,
    val delivery_id: String,
    val storage_path: String?,
    val local_path: String?,
    val taken_at: String,
    val latitude: Double?,
    val longitude: Double?,
    val caption: String,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(tableName = "categories", indices = [Index("code")])
data class CategoryEntity(
    @PrimaryKey val id: String,
    val code: String,
    val name: String,
    val sort_order: Int,
    val active: Boolean,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(tableName = "tariffs", indices = [Index("category_id")])
data class TariffEntity(
    @PrimaryKey val id: String,
    val category_id: String,
    val unit: String,
    val price_per_unit: Double,
    val min_weight: Double,
    val max_weight: Double?,
    val currency: String,
    val effective_from: String,
    val effective_to: String?,
    val active: Boolean,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(tableName = "provinces", indices = [Index("code")])
data class ProvinceEntity(
    @PrimaryKey val id: String,
    val code: String,
    val name: String,
    val shipping_cost_usd: Double = 0.0,
    val active: Boolean = true,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(tableName = "municipalities", indices = [Index("province_id"), Index("code")])
data class MunicipalityEntity(
    @PrimaryKey val id: String,
    val province_id: String,
    val code: String,
    val name: String,
    val active: Boolean = true,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(tableName = "exchange_rates", indices = [Index("source"), Index("effective_at")])
data class ExchangeRateEntity(
    @PrimaryKey val id: String,
    val source: String,
    val rate_cup_per_usd: Double,
    val effective_at: String,
    val active: Boolean = true,
    val notes: String? = null,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(
    tableName = "remittances",
    indices = [Index("code"), Index("customer_id"), Index("recipient_id"), Index("status")],
)
data class RemittanceEntity(
    @PrimaryKey val id: String,
    val code: String,
    val customer_id: String,
    val recipient_id: String,
    val amount_usd: Double,
    val exchange_rate_id: String? = null,
    val exchange_rate_cup_per_usd: Double,
    val amount_cup: Double,
    val fee_usd: Double,
    val total_usd: Double,
    val delivered_cup: Double = 0.0,
    val status: String,
    val payment_method: String? = null,
    val delivered_at: String? = null,
    val delivered_by: String? = null,
    val notes: String? = null,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(tableName = "combos", indices = [Index("name"), Index("active")])
data class ComboEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String? = null,
    val sell_price_usd: Double = 0.0,
    val cost_price_usd: Double = 0.0,
    val image_path: String? = null,
    val active: Boolean = true,
    val parent_combo_id: String? = null,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(tableName = "combo_items", indices = [Index("combo_id")])
data class ComboItemEntity(
    @PrimaryKey val id: String,
    val combo_id: String,
    val name: String,
    val quantity: Double = 1.0,
    val sort_order: Int = 0,
    val purchased: Boolean = false,
    val notes: String? = null,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(
    tableName = "combo_orders",
    indices = [Index("code"), Index("combo_id"), Index("customer_id"), Index("recipient_id"), Index("status")],
)
data class ComboOrderEntity(
    @PrimaryKey val id: String,
    val code: String,
    val combo_id: String,
    val customer_id: String,
    val recipient_id: String,
    val status: String,
    val quantity: Int = 1,
    val price_usd: Double = 0.0,
    val actual_cost_usd: Double = 0.0,
    val notes: String? = null,
    val purchased_at: String? = null,
    val delivered_at: String? = null,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(tableName = "tracking_events", indices = [Index("package_id"), Index("type"), Index("occurred_at")])
data class TrackingEventEntity(
    @PrimaryKey val id: String,
    val package_id: String,
    val type: String,
    val description: String? = null,
    val location: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val photo_path: String? = null,
    val created_by: String? = null,
    val occurred_at: String,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

@Entity(tableName = "notifications", indices = [Index("staff_id"), Index("role"), Index("created_at")])
data class NotificationEntity(
    @PrimaryKey val id: String,
    val staff_id: String? = null,
    val role: String? = null,
    val title: String,
    val message: String,
    val type: String = "info",
    val url: String? = null,
    val read_at: String? = null,
    val data: String? = null,
    val created_at: String,
    val updated_at: String,
    val server_updated_at: String? = null,
    val deleted_at: String? = null,
)

/** Cola local de cambios pendientes de subir a Supabase. */
@Entity(tableName = "outbox", indices = [Index("entity"), Index("entityId")])
data class OutboxEntity(
    @PrimaryKey val id: String,
    val entity: String,
    val entityId: String,
    val operation: String,
    val payload: String,
    val clientUpdatedAt: String,
    val attempts: Int = 0,
    val lastError: String? = null,
)

/** Registro local de conflictos detectados durante el pull. */
@Entity(tableName = "sync_conflicts")
data class SyncConflictEntity(
    @PrimaryKey val id: String,
    val entity: String,
    val entityId: String,
    val localPayload: String,
    val remotePayload: String,
    val detectedAt: String,
)
