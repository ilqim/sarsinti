package com.ilkimeren.sarsinti.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Deprem önbelleği. Okuma sorgularının hepsi bir `minMagnitude` alır: önbellekte eski kurallardan
 * kalmış (ör. Oturum 02'nin M1 kayıtları) bir kayıt, ilk yenilemede silinmeden önce de görünmez.
 * Tablo değiştikçe `Flow` sorguları yeniden yayımlanır.
 */
@Dao
abstract class EarthquakeDao {

    /** Liste filtreleri (Oturum 03). [province] `null` ise tüm iller. En yeni deprem en üstte. */
    @Query(
        """
        SELECT * FROM earthquakes
        WHERE dateUtc >= :sinceMillis
          AND magnitude >= :minMagnitude
          AND (:province IS NULL OR province = :province)
        ORDER BY dateUtc DESC
        """,
    )
    abstract fun observeFiltered(
        sinceMillis: Long,
        minMagnitude: Double,
        province: String?,
    ): Flow<List<EarthquakeEntity>>

    @Query("SELECT * FROM earthquakes WHERE eventId = :eventId")
    abstract fun observeById(eventId: String): Flow<EarthquakeEntity?>

    /**
     * Dikdörtgen bir alan ve zaman aralığındaki depremler (detaydaki "aynı bölgedeki diğer depremler").
     * Kesin mesafe süzmesi repository'de yapılır; bu sorgu yalnızca adayları daraltır.
     */
    @Query(
        """
        SELECT * FROM earthquakes
        WHERE latitude BETWEEN :minLatitude AND :maxLatitude
          AND longitude BETWEEN :minLongitude AND :maxLongitude
          AND dateUtc BETWEEN :fromMillis AND :toMillis
          AND magnitude >= :minMagnitude
          AND eventId != :excludeEventId
        ORDER BY dateUtc DESC
        """,
    )
    abstract fun observeInArea(
        minLatitude: Double,
        maxLatitude: Double,
        minLongitude: Double,
        maxLongitude: Double,
        fromMillis: Long,
        toMillis: Long,
        minMagnitude: Double,
        excludeEventId: String,
    ): Flow<List<EarthquakeEntity>>

    /** İl filtresi seçenekleri. Sıralama Türkçe harflere göre repository'de yapılır. */
    @Query("SELECT DISTINCT province FROM earthquakes WHERE province IS NOT NULL AND magnitude >= :minMagnitude")
    abstract fun observeProvinces(minMagnitude: Double): Flow<List<String>>

    /** Önbellekte gösterilebilir kayıt var mı? (Filtre sonucu boşken "hiç veri yok"tan ayırmak için.) */
    @Query("SELECT COUNT(*) FROM earthquakes WHERE magnitude >= :minMagnitude")
    abstract fun observeCount(minMagnitude: Double): Flow<Int>

    /** Geliştirici araçları (07): sahte deprem kayıtlarını siler. */
    @Query("DELETE FROM earthquakes WHERE eventId LIKE 'test-%'")
    abstract suspend fun deleteTestEarthquakes()

    @Upsert
    abstract suspend fun upsertAll(earthquakes: List<EarthquakeEntity>)

    /** Saklama süresini aşan ve taban büyüklüğün altında kalan kayıtları siler. */
    @Query("DELETE FROM earthquakes WHERE dateUtc < :cutoffMillis OR magnitude < :minMagnitude")
    abstract suspend fun deleteExpired(cutoffMillis: Long, minMagnitude: Double)

    /**
     * Yeni kayıtları yazar, eskileri ve taban altındakileri siler; liste tek seferde güncellenir.
     * Oturum 02'den kalan M1 kayıtları da ilk yenilemede böyle temizlenir (şema değişmediği için
     * migration gerekmez).
     */
    @Transaction
    open suspend fun upsertAndPrune(
        earthquakes: List<EarthquakeEntity>,
        cutoffMillis: Long,
        minMagnitude: Double,
    ) {
        upsertAll(earthquakes)
        deleteExpired(cutoffMillis, minMagnitude)
    }
}
