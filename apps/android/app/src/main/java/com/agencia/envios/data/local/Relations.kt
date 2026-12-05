package com.agencia.envios.data.local

import androidx.room.ColumnInfo

/** Fila combinada de paquete + destinatario + entrega para las pantallas de reparto. */
data class PackageRow(
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "code") val code: String,
    @ColumnInfo(name = "description") val description: String,
    @ColumnInfo(name = "total_weight_lb") val totalWeightLb: Double,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "recipient_id") val recipientId: String,
    @ColumnInfo(name = "first_name") val firstName: String,
    @ColumnInfo(name = "last_name") val lastName: String,
    @ColumnInfo(name = "phone_primary") val phonePrimary: String?,
    @ColumnInfo(name = "address_line") val addressLine: String,
    @ColumnInfo(name = "reparto") val reparto: String?,
    @ColumnInfo(name = "municipality") val municipality: String?,
    @ColumnInfo(name = "latitude") val latitude: Double?,
    @ColumnInfo(name = "longitude") val longitude: Double?,
    @ColumnInfo(name = "received_at") val receivedAt: String,
    @ColumnInfo(name = "delivered_at") val deliveredAt: String?,
    @ColumnInfo(name = "delivery_id") val deliveryId: String?,
    @ColumnInfo(name = "delivery_status") val deliveryStatus: String?,
    @ColumnInfo(name = "delivery_person") val deliveryPerson: String?,
    @ColumnInfo(name = "scheduled_date") val scheduledDate: String?,
)

val PackageRow.recipientName: String
    get() = listOfNotNull(firstName, lastName)
        .filter { it.isNotBlank() }
        .joinToString(" ")

val PackageRow.hasLocation: Boolean
    get() = latitude != null && longitude != null

/** Resumen de bulto con número de paquetes y peso calculado. */
data class BagSummary(
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "code") val code: String,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "destination") val destination: String,
    @ColumnInfo(name = "flight_date") val flightDate: String?,
    @ColumnInfo(name = "sealed_at") val sealedAt: String?,
    @ColumnInfo(name = "arrived_at") val arrivedAt: String?,
    @ColumnInfo(name = "total_weight_lb") val totalWeightLb: Double,
    @ColumnInfo(name = "notes") val notes: String?,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
    @ColumnInfo(name = "deleted_at") val deletedAt: String?,
    @ColumnInfo(name = "package_count") val packageCount: Int,
    @ColumnInfo(name = "computed_weight") val computedWeight: Double,
)
