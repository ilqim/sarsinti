package com.ilkimeren.sarsinti.data.model

import com.ilkimeren.sarsinti.data.repository.EarthquakeSyncPolicy

/**
 * Liste ve harita tarih filtresi. Özel tarih aralığı yoktur (Oturum 03 kararı). 30 gün 05'te
 * kaldırıldı: AFAD `apiv2` yalnızca ~son 8 günü veriyor.
 */
enum class TimeRange(val durationMillis: Long) {
    LAST_24_HOURS(DAY_MILLIS),
    LAST_7_DAYS(7 * DAY_MILLIS),
}

/**
 * Liste büyüklük filtresi (Oturum 03 kararı). Sınırlar renk koduyla aynıdır; [ALL] taban büyüklüktür.
 */
enum class MagnitudeFilter(val minMagnitude: Double) {
    ALL(EarthquakeSyncPolicy.MIN_MAGNITUDE),
    M3_PLUS(3.0),
    M4_PLUS(4.0),
    M5_PLUS(5.0),
}

/**
 * Depremler listesinde seçili filtreler. Varsayılan: son 7 gün, tüm büyüklükler, tüm iller.
 * Uzaklık filtresi Konumum ile birlikte (Oturum 06) eklenecek.
 */
data class EarthquakeFilter(
    val timeRange: TimeRange = TimeRange.LAST_7_DAYS,
    val magnitude: MagnitudeFilter = MagnitudeFilter.ALL,
    /** `null`: tüm iller. */
    val province: String? = null,
) {
    val isDefault: Boolean
        get() = this == EarthquakeFilter()

    /** Varsayılandan farklı filtre sayısı (çip üzerindeki rozet için). */
    val activeCount: Int
        get() = listOf(
            timeRange != TimeRange.LAST_7_DAYS,
            magnitude != MagnitudeFilter.ALL,
            province != null,
        ).count { it }

    /** Filtreyi verilen "şimdi" anına göre bir önbellek sorgusuna çevirir. */
    fun toQuery(nowMillis: Long): EarthquakeQuery = EarthquakeQuery(
        sinceMillis = nowMillis - timeRange.durationMillis,
        minMagnitude = magnitude.minMagnitude,
        province = province,
    )
}

/** Önbelleğe gidecek sorgu: [sinceMillis] anından sonraki, en az [minMagnitude] büyüklüğündeki depremler. */
data class EarthquakeQuery(
    val sinceMillis: Long,
    val minMagnitude: Double,
    val province: String?,
)

private const val DAY_MILLIS: Long = 24L * 60 * 60 * 1000
