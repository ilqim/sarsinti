package com.ilkimeren.sarsinti.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import com.ilkimeren.sarsinti.data.model.AssemblyArea
import kotlinx.coroutines.flow.Flow

/** Toplanma alanı önbelleği (bağlam 3.10, 15). Kaynak OpenStreetMap. */
@Entity(tableName = "assembly_areas", indices = [Index("latitude"), Index("longitude")])
data class AssemblyAreaEntity(
    @PrimaryKey val osmKey: String,
    val name: String?,
    val latitude: Double,
    val longitude: Double,
    /** Son indirildiği an, epoch milisaniye. */
    val fetchedAt: Long,
) {
    fun toModel() = AssemblyArea(osmKey, name, latitude, longitude)
}

/** Hangi bölge (ızgara hücresi + yarıçap) ne zaman sorgulandı; aynı bölge 7 gün yeniden sorgulanmaz. */
@Entity(tableName = "assembly_queries")
data class AssemblyQueryEntity(
    @PrimaryKey val key: String,
    val fetchedAt: Long,
)

@Dao
interface AssemblyAreaDao {

    @Upsert
    suspend fun upsertAreas(areas: List<AssemblyAreaEntity>)

    @Upsert
    suspend fun upsertQuery(query: AssemblyQueryEntity)

    @Query("SELECT * FROM assembly_queries WHERE `key` = :key")
    suspend fun findQuery(key: String): AssemblyQueryEntity?

    @Query(
        "SELECT * FROM assembly_areas WHERE latitude BETWEEN :minLat AND :maxLat " +
            "AND longitude BETWEEN :minLon AND :maxLon",
    )
    suspend fun inBox(minLat: Double, maxLat: Double, minLon: Double, maxLon: Double): List<AssemblyAreaEntity>

    /** Harita katmanı: önbellekteki tüm alanlar. */
    @Query("SELECT * FROM assembly_areas")
    fun observeAll(): Flow<List<AssemblyAreaEntity>>

    /** Çok eski kayıtlar temizlenir (bölge yeniden sorgulanınca tekrar gelir). */
    @Query("DELETE FROM assembly_areas WHERE fetchedAt < :before")
    suspend fun deleteOlderThan(before: Long)

    @Query("DELETE FROM assembly_queries WHERE fetchedAt < :before")
    suspend fun deleteQueriesOlderThan(before: Long)
}
