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
