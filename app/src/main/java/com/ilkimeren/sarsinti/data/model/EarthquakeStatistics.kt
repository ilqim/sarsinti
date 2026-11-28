package com.ilkimeren.sarsinti.data.model

import com.ilkimeren.sarsinti.util.MagnitudeLevel
import java.time.LocalDateTime

/**
 * İstatistik ekranının dönemi (Türkiye saatiyle).
 * - 24 saat: şu anki saat ve önceki 23 saat, saatlik çubuklar.
 * - 7 gün: bugün ve önceki 6 gün, günlük çubuklar.
 * 30 gün 05'te kaldırıldı (AFAD `apiv2` yalnızca ~son 8 günü veriyor).
 */
enum class StatisticsPeriod(val bucketCount: Int, val isHourly: Boolean) {
    LAST_24_HOURS(24, isHourly = true),
    LAST_7_DAYS(7, isHourly = false),
}

/** Grafikteki bir çubuk: bir saat ya da bir takvim günü. */
data class CountBucket(val start: LocalDateTime, val count: Int)

/** Bir büyüklük aralığındaki deprem sayısı (renk koduyla aynı aralıklar). */
data class MagnitudeCount(val level: MagnitudeLevel, val count: Int)

/** Bir ildeki deprem sayısı. */
data class ProvinceCount(val province: String, val count: Int)

/** Bir dönemin özet istatistikleri; `util/StatisticsCalculator` hesaplar. */
data class EarthquakeStatistics(
    val total: Int,
    /** Dönemdeki her saat/gün, eskiden yeniye; depremsiz olanlar 0. */
    val buckets: List<CountBucket>,
    /** Dört aralığın hepsi, sırayla (M2, M3, M4, M5+). */
    val magnitudes: List<MagnitudeCount>,
    /** En çok deprem olan iller, çoktan aza. İl bilgisi olmayan (ör. açık deniz) depremler sayılmaz. */
    val topProvinces: List<ProvinceCount>,
    /** Dönemin en büyük depremi; deprem yoksa `null`. */
    val strongest: Earthquake?,
    /** Çubuk başına ortalama (saatlik ya da günlük). */
    val averagePerBucket: Double,
    /** Konumum çevresinin özeti; Konumum seçilmemişse `null`. */
    val region: RegionSummary? = null,
)

/** Konumum'a [radiusKm] içindeki depremlerin dönem özeti. */
data class RegionSummary(
    val radiusKm: Int,
    val count: Int,
    /** Bölgedeki en büyük deprem ve Konumum'a uzaklığı; deprem yoksa `null`. */
    val strongest: NearbyEarthquake?,
    /** Konumum'a en yakın deprem; deprem yoksa `null`. */
    val closest: NearbyEarthquake?,
)
