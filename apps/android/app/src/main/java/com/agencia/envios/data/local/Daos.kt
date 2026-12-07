package com.agencia.envios.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {
    @Query("SELECT COUNT(*) FROM categories")
    suspend fun categoryCount(): Int

    @Query("SELECT COUNT(*) FROM tariffs")
    suspend fun tariffCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(items: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTariffs(items: List<TariffEntity>)

    @Query("SELECT * FROM categories WHERE deleted_at IS NULL ORDER BY sort_order")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM tariffs WHERE deleted_at IS NULL ORDER BY price_per_unit")
    fun observeTariffs(): Flow<List<TariffEntity>>
}

@Dao
interface CustomerDao {
    @Query("SELECT COUNT(*) FROM customers")
    suspend fun count(): Int

    @Query("SELECT * FROM customers WHERE deleted_at IS NULL ORDER BY last_name, first_name")
    fun observeAll(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE id = :id")
    suspend fun getById(id: String): CustomerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CustomerEntity>)
}

@Dao
interface RecipientDao {
    @Query("SELECT COUNT(*) FROM recipients")
    suspend fun count(): Int

    @Query("SELECT * FROM recipients WHERE deleted_at IS NULL ORDER BY last_name, first_name")
    fun observeAll(): Flow<List<RecipientEntity>>

    @Query("SELECT * FROM recipients WHERE id = :id")
    suspend fun getById(id: String): RecipientEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<RecipientEntity>)
}

@Dao
interface PackageDao {
    @Query(
        """
        SELECT p.id, p.code, p.description, p.total_weight_lb, p.status, p.recipient_id,
               r.first_name, r.last_name, r.phone_primary, r.address_line, r.reparto,
               r.municipality, r.latitude, r.longitude, p.received_at, p.delivered_at,
               d.id AS delivery_id, d.status AS delivery_status,
               d.delivery_person AS delivery_person, d.scheduled_date AS scheduled_date
        FROM packages p
        INNER JOIN recipients r ON r.id = p.recipient_id
        LEFT JOIN deliveries d ON d.package_id = p.id AND d.deleted_at IS NULL
        WHERE p.deleted_at IS NULL AND r.deleted_at IS NULL
        ORDER BY p.received_at DESC
        """,
    )
    fun observePackageRows(): Flow<List<PackageRow>>

    @Query(
        """
        SELECT p.* FROM packages p
        INNER JOIN bag_packages bp ON bp.package_id = p.id
        WHERE bp.bag_id = :bagId AND bp.deleted_at IS NULL AND p.deleted_at IS NULL
        ORDER BY p.code
        """,
    )
    fun observePackagesInBag(bagId: String): Flow<List<PackageEntity>>

    @Query(
        """
        SELECT p.* FROM packages p
        INNER JOIN bag_packages bp ON bp.package_id = p.id
        WHERE bp.bag_id = :bagId AND bp.deleted_at IS NULL AND p.deleted_at IS NULL
        ORDER BY p.code
        """,
    )
    suspend fun packagesInBag(bagId: String): List<PackageEntity>

    @Query("SELECT * FROM packages WHERE id = :id")
    suspend fun getById(id: String): PackageEntity?

    @Query("SELECT COUNT(*) FROM packages")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<PackageEntity>)

    @Update
    suspend fun update(item: PackageEntity)
}

@Dao
interface PackageItemDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<PackageItemEntity>)
}

@Dao
interface BagDao {
    @Query(
        """
        SELECT b.id, b.code, b.status, b.destination, b.flight_date, b.sealed_at,
               b.arrived_at, b.total_weight_lb, b.notes, b.created_at, b.updated_at,
               b.deleted_at,
               COUNT(bp.package_id) AS package_count,
               COALESCE(SUM(p.total_weight_lb), 0) AS computed_weight
        FROM bags b
        LEFT JOIN bag_packages bp ON bp.bag_id = b.id AND bp.deleted_at IS NULL
        LEFT JOIN packages p ON p.id = bp.package_id AND p.deleted_at IS NULL
        WHERE b.deleted_at IS NULL
        GROUP BY b.id
        ORDER BY b.created_at DESC
        """,
    )
    fun observeSummaries(): Flow<List<BagSummary>>

    @Query("SELECT * FROM bags WHERE id = :id")
    suspend fun getById(id: String): BagEntity?

    @Query("SELECT COUNT(*) FROM bags")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<BagEntity>)

    @Update
    suspend fun update(item: BagEntity)
}

@Dao
interface BagPackageDao {
    @Query("SELECT COUNT(*) FROM bag_packages")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<BagPackageEntity>)
}

@Dao
interface DeliveryDao {
    @Query("SELECT * FROM deliveries WHERE package_id = :packageId AND deleted_at IS NULL LIMIT 1")
    fun observeByPackage(packageId: String): Flow<DeliveryEntity?>

    @Query("SELECT * FROM deliveries WHERE package_id = :packageId AND deleted_at IS NULL LIMIT 1")
    suspend fun getByPackageId(packageId: String): DeliveryEntity?

    @Query("SELECT COUNT(*) FROM deliveries")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<DeliveryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: DeliveryEntity)

    @Update
    suspend fun update(item: DeliveryEntity)
}

@Dao
interface DeliveryPhotoDao {
    @Query("SELECT * FROM delivery_photos WHERE delivery_id = :deliveryId AND deleted_at IS NULL ORDER BY taken_at DESC")
    fun observeByDelivery(deliveryId: String): Flow<List<DeliveryPhotoEntity>>

    @Query("SELECT COUNT(*) FROM delivery_photos")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: DeliveryPhotoEntity)
}

@Dao
interface OutboxDao {
    @Query("SELECT * FROM outbox ORDER BY clientUpdatedAt ASC")
    suspend fun all(): List<OutboxEntity>

    @Query("SELECT * FROM outbox WHERE entity = :entity AND entityId = :entityId LIMIT 1")
    suspend fun find(entity: String, entityId: String): OutboxEntity?

    @Query("DELETE FROM outbox WHERE entity = :entity AND entityId = :entityId")
    suspend fun deleteForEntity(entity: String, entityId: String)

    @Query("DELETE FROM outbox WHERE id = :id")
    suspend fun delete(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: OutboxEntity)

    @Query("UPDATE outbox SET attempts = :attempts, lastError = :error WHERE id = :id")
    suspend fun updateError(id: String, attempts: Int, error: String?)

    @Query("SELECT COUNT(*) FROM outbox")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM outbox")
    suspend fun count(): Int
}

@Dao
interface SyncConflictDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: SyncConflictEntity)

    @Query("SELECT COUNT(*) FROM sync_conflicts")
    fun observeCount(): Flow<Int>
}


data class RemittanceRow(
    val id: String,
    val code: String,
    val customer_id: String,
    val recipient_id: String,
    val amount_usd: Double,
    val exchange_rate_cup_per_usd: Double,
    val amount_cup: Double,
    val fee_usd: Double,
    val total_usd: Double,
    val delivered_cup: Double,
    val status: String,
    val payment_method: String?,
    val delivered_at: String?,
    val notes: String?,
    val created_at: String,
    val updated_at: String,
    val customer_name: String?,
    val recipient_name: String?,
)

@Dao
interface RemittanceDao {
    @Query(
        """
        SELECT r.id, r.code, r.customer_id, r.recipient_id, r.amount_usd,
               r.exchange_rate_cup_per_usd, r.amount_cup, r.fee_usd, r.total_usd,
               r.delivered_cup, r.status, r.payment_method, r.delivered_at, r.notes,
               r.created_at, r.updated_at,
               (c.first_name || ' ' || c.last_name) AS customer_name,
               (rec.first_name || ' ' || rec.last_name) AS recipient_name
        FROM remittances r
        LEFT JOIN customers c ON c.id = r.customer_id
        LEFT JOIN recipients rec ON rec.id = r.recipient_id
        WHERE r.deleted_at IS NULL
        ORDER BY r.created_at DESC
        """
    )
    fun observeRows(): Flow<List<RemittanceRow>>

    @Query("SELECT * FROM remittances WHERE id = :id")
    suspend fun getById(id: String): RemittanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: RemittanceEntity)

    @Update
    suspend fun update(item: RemittanceEntity)
}

data class ComboOrderRow(
    val id: String,
    val code: String,
    val combo_id: String,
    val combo_name: String?,
    val customer_id: String,
    val recipient_id: String,
    val status: String,
    val quantity: Int,
    val price_usd: Double,
    val actual_cost_usd: Double,
    val notes: String?,
    val created_at: String,
    val updated_at: String,
    val customer_name: String?,
    val recipient_name: String?,
)

@Dao
interface ComboDao {
    @Query("SELECT * FROM combos WHERE deleted_at IS NULL ORDER BY name")
    fun observeCombos(): Flow<List<ComboEntity>>

    @Query("SELECT * FROM combo_items WHERE deleted_at IS NULL ORDER BY sort_order, name")
    fun observeItems(): Flow<List<ComboItemEntity>>

    @Query(
        """
        SELECT o.id, o.code, o.combo_id, c.name AS combo_name, o.customer_id, o.recipient_id,
               o.status, o.quantity, o.price_usd, o.actual_cost_usd, o.notes, o.created_at, o.updated_at,
               (cu.first_name || ' ' || cu.last_name) AS customer_name,
               (r.first_name || ' ' || r.last_name) AS recipient_name
        FROM combo_orders o
        LEFT JOIN combos c ON c.id = o.combo_id
        LEFT JOIN customers cu ON cu.id = o.customer_id
        LEFT JOIN recipients r ON r.id = o.recipient_id
        WHERE o.deleted_at IS NULL
        ORDER BY o.created_at DESC
        """
    )
    fun observeOrderRows(): Flow<List<ComboOrderRow>>

    @Query("SELECT * FROM combos WHERE id = :id")
    suspend fun getCombo(id: String): ComboEntity?

    @Query("SELECT * FROM combo_orders WHERE id = :id")
    suspend fun getOrder(id: String): ComboOrderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCombo(item: ComboEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: ComboItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(item: ComboOrderEntity)

    @Update
    suspend fun updateOrder(item: ComboOrderEntity)
}

@Dao
interface TrackingDao {
    @Query("SELECT * FROM tracking_events WHERE package_id = :packageId AND deleted_at IS NULL ORDER BY occurred_at DESC")
    fun observeByPackage(packageId: String): Flow<List<TrackingEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: TrackingEventEntity)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications WHERE deleted_at IS NULL ORDER BY created_at DESC")
    fun observeAll(): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE deleted_at IS NULL AND read_at IS NULL")
    fun observeUnreadCount(): Flow<Int>

    @Query("SELECT * FROM notifications WHERE id = :id")
    suspend fun getById(id: String): NotificationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: NotificationEntity)

    @Update
    suspend fun update(item: NotificationEntity)
}
