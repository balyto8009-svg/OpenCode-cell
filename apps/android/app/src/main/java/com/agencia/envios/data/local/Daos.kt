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

    @Query("SELECT * FROM customers WHERE id = :id")
    suspend fun getById(id: String): CustomerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CustomerEntity>)
}

@Dao
interface RecipientDao {
    @Query("SELECT COUNT(*) FROM recipients")
    suspend fun count(): Int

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
