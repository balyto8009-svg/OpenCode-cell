package com.agencia.envios.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.agencia.envios.data.local.AgenciaDatabase
import com.agencia.envios.data.local.BagEntity
import com.agencia.envios.data.local.BagSummary
import com.agencia.envios.data.local.ComboEntity
import com.agencia.envios.data.local.ComboItemEntity
import com.agencia.envios.data.local.ComboOrderEntity
import com.agencia.envios.data.local.ComboOrderRow
import com.agencia.envios.data.local.DeliveryEntity
import com.agencia.envios.data.local.DeliveryPhotoEntity
import com.agencia.envios.data.local.NotificationEntity
import com.agencia.envios.data.local.OutboxEntity
import com.agencia.envios.data.local.PackageEntity
import com.agencia.envios.data.local.PackageRow
import com.agencia.envios.data.local.RemittanceEntity
import com.agencia.envios.data.local.RemittanceRow
import com.agencia.envios.data.local.TrackingEventEntity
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
    private val remittanceDao = database.remittanceDao()
    private val comboDao = database.comboDao()
    private val trackingDao = database.trackingDao()
    private val notificationDao = database.notificationDao()
    private val outboxDao = database.outboxDao()

    val packages: Flow<List<PackageRow>> = packageDao.observePackageRows()
    val bags: Flow<List<BagSummary>> = bagDao.observeSummaries()
    val customers = database.customerDao().observeAll()
    val recipients = database.recipientDao().observeAll()
    val remittances: Flow<List<RemittanceRow>> = remittanceDao.observeRows()
    val combos: Flow<List<ComboEntity>> = comboDao.observeCombos()
    val comboItems: Flow<List<ComboItemEntity>> = comboDao.observeItems()
    val comboOrders: Flow<List<ComboOrderRow>> = comboDao.observeOrderRows()
    val notifications: Flow<List<NotificationEntity>> = notificationDao.observeAll()
    val unreadNotifications: Flow<Int> = notificationDao.observeUnreadCount()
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

    fun observeTracking(packageId: String): Flow<List<TrackingEventEntity>> =
        trackingDao.observeByPackage(packageId)

    // --- Remesas ---
    suspend fun saveRemittance(
        id: String?,
        code: String,
        customerId: String,
        recipientId: String,
        amountUsd: Double,
        rate: Double,
        feeUsd: Double,
        notes: String?,
    ): RemittanceEntity {
        val now = nowIso()
        val existing = id?.let { remittanceDao.getById(it) }
        val amountCup = amountUsd * rate
        val entity = RemittanceEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            code = existing?.code ?: code,
            customer_id = customerId,
            recipient_id = recipientId,
            amount_usd = amountUsd,
            exchange_rate_id = existing?.exchange_rate_id,
            exchange_rate_cup_per_usd = rate,
            amount_cup = amountCup,
            fee_usd = feeUsd,
            total_usd = amountUsd + feeUsd,
            delivered_cup = amountCup,
            status = existing?.status ?: "pending",
            payment_method = existing?.payment_method,
            delivered_at = existing?.delivered_at,
            delivered_by = existing?.delivered_by,
            notes = notes?.trim()?.ifBlank { null },
            created_at = existing?.created_at ?: now,
            updated_at = now,
            deleted_at = existing?.deleted_at,
        )
        database.withTransaction {
            remittanceDao.insert(entity)
            enqueue("remittances", entity.id, if (existing == null) "insert" else "update", JsonPayloads.remittancePayload(entity), now)
        }
        return entity
    }

    suspend fun updateRemittanceStatus(id: String, status: String) {
        val existing = remittanceDao.getById(id) ?: return
        val now = nowIso()
        val updated = existing.copy(
            status = status,
            delivered_at = if (status == "delivered") now else existing.delivered_at,
            updated_at = now,
        )
        database.withTransaction {
            remittanceDao.update(updated)
            enqueue("remittances", updated.id, "update", JsonPayloads.remittancePayload(updated), now)
        }
    }

    // --- Combos ---
    suspend fun saveComboOrder(
        id: String?,
        code: String,
        comboId: String,
        customerId: String,
        recipientId: String,
        quantity: Int,
        priceUsd: Double,
        actualCostUsd: Double,
        notes: String?,
    ): ComboOrderEntity {
        val now = nowIso()
        val existing = id?.let { comboDao.getOrder(it) }
        val entity = ComboOrderEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            code = existing?.code ?: code,
            combo_id = comboId,
            customer_id = customerId,
            recipient_id = recipientId,
            status = existing?.status ?: "requested",
            quantity = quantity,
            price_usd = priceUsd,
            actual_cost_usd = actualCostUsd,
            notes = notes?.trim()?.ifBlank { null },
            purchased_at = existing?.purchased_at,
            delivered_at = existing?.delivered_at,
            created_at = existing?.created_at ?: now,
            updated_at = now,
            deleted_at = existing?.deleted_at,
        )
        database.withTransaction {
            comboDao.insertOrder(entity)
            enqueue("combo_orders", entity.id, if (existing == null) "insert" else "update", JsonPayloads.comboOrderPayload(entity), now)
        }
        return entity
    }

    suspend fun updateComboOrderStatus(id: String, status: String) {
        val existing = comboDao.getOrder(id) ?: return
        val now = nowIso()
        val updated = existing.copy(
            status = status,
            purchased_at = if (status == "purchased" && existing.purchased_at == null) now else existing.purchased_at,
            delivered_at = if (status == "delivered") now else existing.delivered_at,
            updated_at = now,
        )
        database.withTransaction {
            comboDao.updateOrder(updated)
            enqueue("combo_orders", updated.id, "update", JsonPayloads.comboOrderPayload(updated), now)
        }
    }

    suspend fun saveCombo(id: String?, name: String, description: String?, sellPriceUsd: Double) {
        val now = nowIso()
        val existing = id?.let { comboDao.getCombo(it) }
        val entity = ComboEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = name.trim(),
            description = description?.trim()?.ifBlank { null },
            sell_price_usd = sellPriceUsd,
            cost_price_usd = existing?.cost_price_usd ?: 0.0,
            image_path = existing?.image_path,
            active = existing?.active ?: true,
            parent_combo_id = existing?.parent_combo_id,
            created_at = existing?.created_at ?: now,
            updated_at = now,
            deleted_at = existing?.deleted_at,
        )
        database.withTransaction {
            comboDao.insertCombo(entity)
            enqueue("combos", entity.id, if (existing == null) "insert" else "update", JsonPayloads.comboPayload(entity), now)
        }
    }

    suspend fun saveComboItem(comboId: String, name: String, quantity: Double) {
        val now = nowIso()
        val entity = ComboItemEntity(
            id = UUID.randomUUID().toString(),
            combo_id = comboId,
            name = name.trim(),
            quantity = quantity,
            sort_order = 0,
            purchased = false,
            notes = null,
            created_at = now,
            updated_at = now,
        )
        database.withTransaction {
            comboDao.insertItem(entity)
            enqueue("combo_items", entity.id, "insert", JsonPayloads.comboItemPayload(entity), now)
        }
    }

    suspend fun toggleComboItemPurchased(item: ComboItemEntity) {
        val now = nowIso()
        val updated = item.copy(purchased = !item.purchased, updated_at = now)
        database.withTransaction {
            comboDao.insertItem(updated)
            enqueue("combo_items", updated.id, "update", JsonPayloads.comboItemPayload(updated), now)
        }
    }

    // --- Tracking ---
    suspend fun addTrackingEvent(packageId: String, type: String, location: String?, description: String?) {
        val now = nowIso()
        val event = TrackingEventEntity(
            id = UUID.randomUUID().toString(),
            package_id = packageId,
            type = type,
            description = description?.trim()?.ifBlank { null },
            location = location?.trim()?.ifBlank { null },
            latitude = null,
            longitude = null,
            photo_path = null,
            created_by = null,
            occurred_at = now,
            created_at = now,
            updated_at = now,
        )
        database.withTransaction {
            trackingDao.insert(event)
            enqueue("tracking_events", event.id, "insert", JsonPayloads.trackingEventPayload(event), now)
        }
    }

    // --- Notificaciones ---
    suspend fun createNotification(title: String, message: String, type: String, role: String?, url: String?) {
        val now = nowIso()
        val notification = NotificationEntity(
            id = UUID.randomUUID().toString(),
            staff_id = null,
            role = role?.trim()?.ifBlank { null },
            title = title.trim(),
            message = message.trim(),
            type = type,
            url = url?.trim()?.ifBlank { null },
            read_at = null,
            data = null,
            created_at = now,
            updated_at = now,
        )
        database.withTransaction {
            notificationDao.insert(notification)
            enqueue("notifications", notification.id, "insert", JsonPayloads.notificationPayload(notification), now)
        }
    }

    suspend fun markNotificationRead(id: String) {
        val existing = notificationDao.getById(id) ?: return
        val now = nowIso()
        val updated = existing.copy(read_at = now, updated_at = now)
        database.withTransaction {
            notificationDao.update(updated)
            enqueue("notifications", updated.id, "update", JsonPayloads.notificationPayload(updated), now)
        }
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
