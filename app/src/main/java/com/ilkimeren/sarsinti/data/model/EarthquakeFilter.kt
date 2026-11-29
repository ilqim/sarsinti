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

/** Konumum'a uzaklık filtresi seçenekleri (km). Bildirim kuralı seçenekleriyle aynıdır. */
val DISTANCE_FILTER_OPTIONS_KM: List<Int> = NotificationRule.DISTANCE_OPTIONS_KM

/**
 * Depremler listesinde seçili filtreler. Varsayılan: son 7 gün, tüm büyüklükler, tüm iller,
 * uzaklık sınırı yok. Uzaklık filtresi Konumum seçilmemişse uygulanmaz (Oturum 06).
 */
data class EarthquakeFilter(
    val timeRange: TimeRange = TimeRange.LAST_7_DAYS,
    val magnitude: MagnitudeFilter = MagnitudeFilter.ALL,
    /** `null`: tüm iller. */
    val province: String? = null,
    /** `null`: uzaklık sınırı yok. Yalnızca Konumum varsa etkilidir. */
    val maxDistanceKm: Int? = null,
) {
    val isDefault: Boolean
        get() = this == EarthquakeFilter()

    /** Varsayılandan farklı filtre sayısı (çip üzerindeki rozet için). */
    val activeCount: Int
        get() = listOf(
            timeRange != TimeRange.LAST_7_DAYS,
            magnitude != MagnitudeFilter.ALL,
            province != null,
            maxDistanceKm != null,
        ).count { it }

    /**
     * Filtreyi verilen "şimdi" anına göre bir önbellek sorgusuna çevirir. [home] yoksa uzaklık
     * sınırı yok sayılır.
     */
    fun toQuery(nowMillis: Long, home: HomeLocation? = null): EarthquakeQuery = EarthquakeQuery(
        sinceMillis = nowMillis - timeRange.durationMillis,
        minMagnitude = magnitude.minMagnitude,
        province = province,
        area = if (home != null && maxDistanceKm != null) {
            DistanceArea(home.latitude, home.longitude, maxDistanceKm.toDouble())
        } else {
            null
        },
    )
}

/**
 * Önbelleğe gidecek sorgu: [sinceMillis] anından sonraki, en az [minMagnitude] büyüklüğündeki
 * depremler; [area] verilmişse yalnızca o dairenin içindekiler.
 */
data class EarthquakeQuery(
    val sinceMillis: Long,
    val minMagnitude: Double,
    val province: String?,
    val area: DistanceArea? = null,
) {
    companion object {
        /** Önbellekteki tüm (M2+) depremler: Ana Sayfa ve widget son depremi buradan bulur (16). */
        val ALL_CACHED = EarthquakeQuery(
            sinceMillis = 0L,
            minMagnitude = EarthquakeSyncPolicy.MIN_MAGNITUDE,
            province = null,
        )
    }
}

/** Merkezden [radiusKm] yarıçaplı daire. */
data class DistanceArea(
    val latitude: Double,
    val longitude: Double,
    val radiusKm: Double,
)

private const val DAY_MILLIS: Long = 24L * 60 * 60 * 1000
