package com.ilkimeren.sarsinti.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Şablondaki bir maddenin durumu (08). Şablonun kendisi kodda (`data/kit/KitTemplate`); burada
 * yalnızca kullanıcının işaretleri tutulur. 09'da son kullanma tarihi bu tabloya eklenecek.
 */
@Entity(tableName = "kit_item_states")
data class KitItemStateEntity(
    @PrimaryKey val itemId: String,
    val isChecked: Boolean,
)

/** Kullanıcının kendi eklediği malzeme (08). [section]: `KitSection` adı. */
@Entity(tableName = "kit_custom_items")
data class KitCustomItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val section: String,
    val name: String,
    val isChecked: Boolean,
    val createdAt: Long,
)

@Dao
interface KitDao {

    @Query("SELECT itemId FROM kit_item_states WHERE isChecked = 1")
    fun observeCheckedIds(): Flow<List<String>>

    @Upsert
    suspend fun upsertState(state: KitItemStateEntity)

    @Query("SELECT * FROM kit_custom_items ORDER BY createdAt")
    fun observeCustomItems(): Flow<List<KitCustomItemEntity>>

    @Insert
    suspend fun insertCustomItem(item: KitCustomItemEntity)

    @Query("UPDATE kit_custom_items SET isChecked = :checked WHERE id = :id")
    suspend fun setCustomChecked(id: Long, checked: Boolean)

    @Query("DELETE FROM kit_custom_items WHERE id = :id")
    suspend fun deleteCustomItem(id: Long)
}
