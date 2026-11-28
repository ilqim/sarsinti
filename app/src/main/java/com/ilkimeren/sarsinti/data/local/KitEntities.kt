package com.ilkimeren.sarsinti.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Şablondaki bir maddenin durumu (08). Şablonun kendisi kodda (`data/kit/KitTemplate`); burada
 * yalnızca kullanıcının işareti ve (09) son kullanma tarihi ile gönderilen son hatırlatma aşaması.
 */
@Entity(tableName = "kit_item_states")
data class KitItemStateEntity(
    @PrimaryKey val itemId: String,
    val isChecked: Boolean,
    /** Son kullanma günü (`LocalDate.toEpochDay`); yoksa `null`. */
    @ColumnInfo(defaultValue = "NULL") val expiryEpochDay: Long? = null,
    /** Gönderilen son hatırlatma aşaması (`KitReminders.STAGE_*`); tarih değişince 0. */
    @ColumnInfo(defaultValue = "0") val expiryNotifiedStage: Int = 0,
)

/** Kullanıcının kendi eklediği malzeme (08). [section]: `KitSection` adı. */
@Entity(tableName = "kit_custom_items")
data class KitCustomItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val section: String,
    val name: String,
    val isChecked: Boolean,
    val createdAt: Long,
    @ColumnInfo(defaultValue = "NULL") val expiryEpochDay: Long? = null,
    @ColumnInfo(defaultValue = "0") val expiryNotifiedStage: Int = 0,
)

@Dao
abstract class KitDao {

    @Query("SELECT * FROM kit_item_states")
    abstract fun observeStates(): Flow<List<KitItemStateEntity>>

    @Query("SELECT * FROM kit_item_states WHERE expiryEpochDay IS NOT NULL")
    abstract suspend fun statesWithExpiry(): List<KitItemStateEntity>

    /** Satır yoksa boş durumla oluşturur (var olan tarih ve aşama korunur). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertIfMissing(state: KitItemStateEntity)

    @Query("UPDATE kit_item_states SET isChecked = :checked WHERE itemId = :itemId")
    abstract suspend fun updateChecked(itemId: String, checked: Boolean)

    @Query("UPDATE kit_item_states SET expiryEpochDay = :expiry, expiryNotifiedStage = 0 WHERE itemId = :itemId")
    abstract suspend fun updateExpiry(itemId: String, expiry: Long?)

    @Query("UPDATE kit_item_states SET expiryNotifiedStage = :stage WHERE itemId = :itemId")
    abstract suspend fun setNotifiedStage(itemId: String, stage: Int)

    @Transaction
    open suspend fun setChecked(itemId: String, checked: Boolean) {
        insertIfMissing(KitItemStateEntity(itemId, isChecked = false))
        updateChecked(itemId, checked)
    }

    @Transaction
    open suspend fun setExpiry(itemId: String, expiryEpochDay: Long?) {
        insertIfMissing(KitItemStateEntity(itemId, isChecked = false))
        updateExpiry(itemId, expiryEpochDay)
    }

    @Query("SELECT * FROM kit_custom_items ORDER BY createdAt")
    abstract fun observeCustomItems(): Flow<List<KitCustomItemEntity>>

    @Query("SELECT * FROM kit_custom_items WHERE expiryEpochDay IS NOT NULL")
    abstract suspend fun customItemsWithExpiry(): List<KitCustomItemEntity>

    @Insert
    abstract suspend fun insertCustomItem(item: KitCustomItemEntity)

    @Query("UPDATE kit_custom_items SET isChecked = :checked WHERE id = :id")
    abstract suspend fun setCustomChecked(id: Long, checked: Boolean)

    @Query("UPDATE kit_custom_items SET expiryEpochDay = :expiry, expiryNotifiedStage = 0 WHERE id = :id")
    abstract suspend fun setCustomExpiry(id: Long, expiry: Long?)

    @Query("UPDATE kit_custom_items SET expiryNotifiedStage = :stage WHERE id = :id")
    abstract suspend fun setCustomNotifiedStage(id: Long, stage: Int)

    @Query("DELETE FROM kit_custom_items WHERE id = :id")
    abstract suspend fun deleteCustomItem(id: Long)
}
