package com.agencia.envios.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.agencia.envios.data.local.AgenciaDatabase
import com.agencia.envios.data.local.BagEntity
import com.agencia.envios.data.local.BagSummary
import com.agencia.envios.data.local.DeliveryEntity
import com.agencia.envios.data.local.DeliveryPhotoEntity
import com.agencia.envios.data.local.OutboxEntity
import com.agencia.envios.data.local.PackageEntity
import com.agencia.envios.data.local.PackageRow
import com.agencia.envios.data.prefs.SettingsRepository
import com.agencia.envios.data.seed.DemoData
import com.agencia.envios.data.seed.SeedData
import com.agencia.envios.data.sync.JsonPayloads
import com.agencia.envios.util.nowIso
import com.agencia.envios.util.todayIso
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonObject

class AppRepository(
    private val context: Context,
    private val database: AgenciaDatabase,
    private val settingsRepository: SettingsRepository,
) {
    private val catalogDao = database.catalogDao()
    private val customerDao = database.customerDao()
    private val recipientDao = database.recipientDao()
    private val packageDao = database.packageDao()
    private val packageItemDao = database.packageItemDao()
    private val bagDao = database.bagDao()
    private val bagPackageDao = database.bagPackageDao()
    private val deliveryDao = database.deliveryDao()
    private val deliveryPhotoDao = database.deliveryPhotoDao()
    private val outboxDao = database.outboxDao()

    val packages: Flow<List<PackageRow>> = packageDao.observePackageRows()
    val bags: Flow<List<BagSummary>> = bagDao.observeSummaries()
    val outboxCount: Flow<Int> = outboxDao.observeCount()
    val conflictCount: Flow<Int> = database.syncConflictDao().observeCount()

    suspend fun seedIfEmpty() {
        database.withTransaction {
            if (catalogDao.categoryCount() == 0) {
                catalogDao.insertCategories(SeedData.categories)
            }
            if (catalogDao.tariffCount() == 0) {
                catalogDao.insertTariffs(SeedData.tariffs)
            }
        }
    }

    suspend fun loadDemoData(): Boolean {
        seedIfEmpty()
        if (customerDao.count() > 0 || packageDao.count() > 0) return false
        val demo = DemoData.create()
        database.withTransaction {
            customerDao.insertAll(demo.customers)
            recipientDao.insertAll(demo.recipients)
            packageDao.insertAll(demo.packages)
            packageItemDao.insertAll(demo.packageItems)
            bagDao.insertAll(demo.bags)
            bagPackageDao.insertAll(demo.bagPackages)
            deliveryDao.insertAll(demo.deliveries)
        }
        return true
    }

    fun observePackagesInBag(bagId: String): Flow<List<PackageEntity>> =
        packageDao.observePackagesInBag(bagId)

    fun observeDeliveryByPackage(packageId: String): Flow<DeliveryEntity?> =
        deliveryDao.observeByPackage(packageId)

    fun observePhotos(deliveryId: String): Flow<List<DeliveryPhotoEntity>> =
        deliveryPhotoDao.observeByDelivery(deliveryId)

    suspend fun getPackage(id: String): PackageEntity? = packageDao.getById(id)

    suspend fun getBag(id: String): BagEntity? = bagDao.getById(id)

    suspend fun markBagArrived(bagId: String): Boolean {
        val bag = bagDao.getById(bagId) ?: return false
        if (bag.status == "received") return false

        val now = nowIso()
        val updatedBag = bag.copy(
            status = "received",
            arrived_at = now,
            updated_at = now,
        )
        val packages = packageDao.packagesInBag(bagId)

        database.withTransaction {
            bagDao.update(updatedBag)
            enqueue("bags", updatedBag.id, "update", JsonPayloads.bagPayload(updatedBag), now)
            packages
                .filter { it.status != "delivered" && it.status != "cancelled" }
                .forEach { pkg ->
                    val updated = pkg.copy(status = "arrived", updated_at = now)
                    packageDao.update(updated)
                    enqueue("packages", updated.id, "update", JsonPayloads.packagePayload(updated), now)
                }
        }
        return true
    }

    suspend fun startDelivery(packageId: String, deliveryPerson: String): Boolean {
        val pkg = packageDao.getById(packageId) ?: return false
        if (pkg.status == "delivered" || pkg.status == "cancelled") return false

        val now = nowIso()
        val recipient = recipientDao.getById(pkg.recipient_id)
        val existing = deliveryDao.getByPackageId(packageId)
        val person = deliveryPerson.trim().ifBlank { "Reparto" }
        val updatedPackage = pkg.copy(status = "out_for_delivery", updated_at = now)
        val delivery = existing?.copy(
            status = "in_progress",
            delivery_person = existing.delivery_person ?: person,
            scheduled_date = existing.scheduled_date ?: todayIso(),
            reparto = existing.reparto ?: recipient?.reparto,
            updated_at = now,
        ) ?: DeliveryEntity(
            id = UUID.randomUUID().toString(),
            package_id = packageId,
            delivery_person = person,
            scheduled_date = todayIso(),
            reparto = recipient?.reparto,
            delivered_at = null,
            status = "in_progress",
            recipient_signature = null,
            notes = null,
            created_at = now,
            updated_at = now,
        )

        database.withTransaction {
            packageDao.update(updatedPackage)
            deliveryDao.insert(delivery)
            enqueue("packages", updatedPackage.id, "update", JsonPayloads.packagePayload(updatedPackage), now)
            enqueue(
                "deliveries",
                delivery.id,
                if (existing == null) "insert" else "update",
                JsonPayloads.deliveryPayload(delivery),
                now,
            )
        }
        return true
    }

    suspend fun deliverWithPhoto(
        row: PackageRow,
        photoFile: File,
        latitude: Double?,
        longitude: Double?,
        notes: String?,
        deliveryPerson: String,
    ): Boolean {
        val pkg = packageDao.getById(row.id) ?: return false
        val now = nowIso()
        val existing = deliveryDao.getByPackageId(row.id)
        val person = deliveryPerson.trim().ifBlank { "Reparto" }
        val cleanNotes = notes?.trim()?.takeIf { it.isNotBlank() }

        val delivery = existing?.copy(
            status = "delivered",
            delivery_person = existing.delivery_person ?: person,
            scheduled_date = existing.scheduled_date ?: todayIso(),
            reparto = existing.reparto ?: row.reparto,
            delivered_at = now,
            notes = cleanNotes ?: existing.notes,
            updated_at = now,
        ) ?: DeliveryEntity(
            id = UUID.randomUUID().toString(),
            package_id = row.id,
            delivery_person = person,
            scheduled_date = todayIso(),
            reparto = row.reparto,
            delivered_at = now,
            status = "delivered",
            recipient_signature = null,
            notes = cleanNotes,
            created_at = now,
            updated_at = now,
        )

        val photo = DeliveryPhotoEntity(
            id = UUID.randomUUID().toString(),
            delivery_id = delivery.id,
            storage_path = null,
            local_path = photoFile.absolutePath,
            taken_at = now,
            latitude = latitude,
            longitude = longitude,
            caption = "Entregado",
            created_at = now,
            updated_at = now,
        )
        val updatedPackage = pkg.copy(
            status = "delivered",
            delivered_at = now,
            updated_at = now,
        )

        database.withTransaction {
            packageDao.update(updatedPackage)
            deliveryDao.insert(delivery)
            deliveryPhotoDao.insert(photo)
            enqueue("packages", updatedPackage.id, "update", JsonPayloads.packagePayload(updatedPackage), now)
            enqueue(
                "deliveries",
                delivery.id,
                if (existing == null) "insert" else "update",
                JsonPayloads.deliveryPayload(delivery),
                now,
            )
            enqueue(
                "delivery_photos",
                photo.id,
                "insert",
                JsonPayloads.deliveryPhotoPayload(photo),
                now,
            )
        }
        return true
    }

    suspend fun pendingOutbox(): Int = outboxDao.count()

    suspend fun deliveryPerson(): String = settingsRepository.settings.first().deliveryPerson

    private suspend fun enqueue(
        entity: String,
        entityId: String,
        operation: String,
        payload: JsonObject,
        updatedAt: String,
    ) {
        outboxDao.deleteForEntity(entity, entityId)
        outboxDao.insert(
            OutboxEntity(
                id = UUID.randomUUID().toString(),
                entity = entity,
                entityId = entityId,
                operation = operation,
                payload = payload.toString(),
                clientUpdatedAt = updatedAt,
            ),
        )
    }
}
