package com.ilkimeren.sarsinti.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class EarthquakeDao {

    /** En yeni deprem en üstte. Tablo değiştikçe yeniden yayımlanır. */
    @Query("SELECT * FROM earthquakes ORDER BY dateUtc DESC")
    abstract fun observeAll(): Flow<List<EarthquakeEntity>>

    @Upsert
    abstract suspend fun upsertAll(earthquakes: List<EarthquakeEntity>)

    @Query("DELETE FROM earthquakes WHERE dateUtc < :cutoffMillis")
    abstract suspend fun deleteOlderThan(cutoffMillis: Long)

    /** Yeni kayıtları yazar ve saklama süresini aşanları siler; liste tek seferde güncellenir. */
    @Transaction
    open suspend fun upsertAndPrune(earthquakes: List<EarthquakeEntity>, cutoffMillis: Long) {
        upsertAll(earthquakes)
        deleteOlderThan(cutoffMillis)
    }
}
