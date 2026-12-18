package com.chahsamosa.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_vendors")
data class CachedVendorEntity(
    @PrimaryKey val id: String,
    val zoneId: String,
    val pincode: String,
    val localityName: String,
    val name: String,
    val specialty: String,
    val address: String,
    val lat: Double,
    val lng: Double,
    val isOpen: Boolean,
    val rating: Double,
    val hygieneScore: Int,
    val tapriProTier: String,
    val isSponsored: Boolean,
    val totalLiveStock: Int,
    val autoStockCount: Int = 0,
    val comboCount: Int,
    val dailyOrderCount: Int,
    val freeCupCredits: Int,
    val monthlyCupTarget: Int,
    val bypassFlagStatus: String,
    val payoutVpa: String,
    val kycStatus: String,
    val bannerUpdatedAt: Long = 0L,
    val ratingCount: Int = 0,
    val isPureVeg: Boolean? = null,
    val acceptsPreorders: Boolean = true,
    val avgFreshnessScore: Int = 85,
    val cachedAt: Long,
)

@Entity(tableName = "cached_orders")
data class CachedOrderEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val vendorId: String,
    val vendorName: String,
    val vendorAddress: String,
    val tokenCode: String,
    val status: String,
    val orderMode: String,
    val paymentMethod: String,
    val grossPaise: Int,
    val instantDiscountPaise: Int,
    val chahCoinsEarned: Int,
    val chahCoinsRedeemed: Int = 0,
    val commissionSlabBps: Int,
    val vendorNetPayablePaise: Int,
    val receiptEmailed: Boolean,
    val vendorLat: Double,
    val vendorLng: Double,
    val refundId: String? = null,
    val foodRating: Int? = null,
    val hygieneRating: Int? = null,
    val freshnessRating: Int? = null,
    val ratedAt: Long? = null,
    val pickupSlotMinutes: Int = 0,
    val vendorPrepMinutes: Int? = null,
    val vendorNote: String? = null,
    val itemsJson: String = "[]",
    val createdAt: Long,
)

@Entity(tableName = "cached_wallets")
data class CachedWalletEntity(
    @PrimaryKey val userId: String,
    val balancePaise: Int,
    val chahCoinsBalance: Int,
    val streakCount: Int,
    val corporateAllowancePaise: Int,
    val chahPassExpiresAt: Long = 0L,
    val cachedAt: Long,
)

@Entity(tableName = "cached_snapshots")
data class CachedSnapshotEntity(
    @PrimaryKey val cacheKey: String,
    val userId: String,
    val jsonPayload: String,
    val updatedAt: Long,
)

@Dao
interface ChahCacheDao {
    @Query("SELECT * FROM cached_vendors WHERE zoneId = :zoneId ORDER BY isSponsored DESC, rating DESC")
    fun observeVendorsForZone(zoneId: String): Flow<List<CachedVendorEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVendors(vendors: List<CachedVendorEntity>)

    @Query("DELETE FROM cached_vendors WHERE zoneId = :zoneId")
    suspend fun clearVendorsForZone(zoneId: String)

    @Query("SELECT * FROM cached_orders WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeOrdersForUser(userId: String): Flow<List<CachedOrderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOrders(orders: List<CachedOrderEntity>)

    @Query("SELECT * FROM cached_wallets WHERE userId = :userId LIMIT 1")
    fun observeWalletForUser(userId: String): Flow<CachedWalletEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWallet(wallet: CachedWalletEntity)

    @Query("SELECT * FROM cached_snapshots WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getSnapshot(cacheKey: String): CachedSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSnapshot(snapshot: CachedSnapshotEntity)

    @Query("DELETE FROM cached_snapshots")
    suspend fun clearAllSnapshots()

    // Multi-user device hygiene: wipe all personal cached records on logout or account switch
    @Query("DELETE FROM cached_orders")
    suspend fun clearAllCachedOrders()

    @Query("DELETE FROM cached_wallets")
    suspend fun clearAllCachedWallets()
}

@Database(
    entities = [
        CachedVendorEntity::class,
        CachedOrderEntity::class,
        CachedWalletEntity::class,
        CachedSnapshotEntity::class,
    ],
    version = 8,
    exportSchema = false,
)
abstract class ChahSamosaDatabase : RoomDatabase() {
    abstract fun chahCacheDao(): ChahCacheDao

    companion object {
        @Volatile
        private var instance: ChahSamosaDatabase? = null

        fun getInstance(context: Context): ChahSamosaDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChahSamosaDatabase::class.java,
                    "chahsamosa_l2_cache.db",
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { instance = it }
            }
    }
}
