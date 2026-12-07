package com.agencia.envios.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        CustomerEntity::class,
        RecipientEntity::class,
        PackageEntity::class,
        PackageItemEntity::class,
        PackagePhotoEntity::class,
        InvoiceEntity::class,
        InvoiceLineEntity::class,
        BagEntity::class,
        BagPackageEntity::class,
        BagPhotoEntity::class,
        DeliveryEntity::class,
        DeliveryPhotoEntity::class,
        CategoryEntity::class,
        TariffEntity::class,
        ProvinceEntity::class,
        MunicipalityEntity::class,
        ExchangeRateEntity::class,
        RemittanceEntity::class,
        ComboEntity::class,
        ComboItemEntity::class,
        ComboOrderEntity::class,
        TrackingEventEntity::class,
        NotificationEntity::class,
        OutboxEntity::class,
        SyncConflictEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AgenciaDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogDao
    abstract fun customerDao(): CustomerDao
    abstract fun recipientDao(): RecipientDao
    abstract fun packageDao(): PackageDao
    abstract fun packageItemDao(): PackageItemDao
    abstract fun bagDao(): BagDao
    abstract fun bagPackageDao(): BagPackageDao
    abstract fun deliveryDao(): DeliveryDao
    abstract fun deliveryPhotoDao(): DeliveryPhotoDao
    abstract fun remittanceDao(): RemittanceDao
    abstract fun comboDao(): ComboDao
    abstract fun trackingDao(): TrackingDao
    abstract fun notificationDao(): NotificationDao
    abstract fun outboxDao(): OutboxDao
    abstract fun syncConflictDao(): SyncConflictDao

    companion object {
        @Volatile
        private var instance: AgenciaDatabase? = null

        fun get(context: Context): AgenciaDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AgenciaDatabase::class.java,
                    "agencia_envios.db",
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
