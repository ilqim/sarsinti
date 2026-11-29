package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.HomeLocation
import com.ilkimeren.sarsinti.data.model.UserSettings

/** Ana Sayfa'daki "Son 24 saat" kartı (16). */
data class DaySummary(
    val count: Int,
    /** En büyük deprem; eşitlikte daha yenisi. Deprem yoksa `null`. */
    val strongest: Earthquake?,
    /** Konumum'a [HomeSummaryCalculator.NEAR_HOME_RADIUS_KM] içindeki deprem sayısı; Konumum yoksa `null`. */
    val nearHomeCount: Int?,
)

/** Ana Sayfa ve widget'ın deprem özetleri (16). Android'den bağımsız, birim testli. */
object HomeSummaryCalculator {

    const val DAY_MILLIS: Long = 24L * 60 * 60 * 1000

    /** "Konumunuzun 100 km çevresinde" (İstatistikler'deki "Bölgeniz" kartıyla aynı yarıçap). */
    const val NEAR_HOME_RADIUS_KM: Double = 100.0

    /** En yeni deprem; liste boşsa `null`. */
    fun latest(earthquakes: List<Earthquake>): Earthquake? = earthquakes.maxByOrNull { it.timeMillis }

    /** [nowMillis] anından önceki 24 saatin özeti (sınır dahil). */
    fun lastDay(earthquakes: List<Earthquake>, home: HomeLocation?, nowMillis: Long): DaySummary {
        val since = nowMillis - DAY_MILLIS
        val recent = earthquakes.filter { it.timeMillis >= since }
        val strongest = recent.maxWithOrNull(compareBy<Earthquake>({ it.magnitude }, { it.timeMillis }))
        val nearHome = home?.let { h ->
            recent.count { kmBetween(h, it) <= NEAR_HOME_RADIUS_KM }
        }
        return DaySummary(count = recent.size, strongest = strongest, nearHomeCount = nearHome)
    }

    /** Widget'ın "sizin için" penceresi: listedeki gibi son 7 gün. */
    const val MATCH_WINDOW_MILLIS: Long = 7 * DAY_MILLIS

    /**
     * Widget (16b, kullanıcı kararı): bildirim kuralına (büyüklük + Konumum'a uzaklık ya da takip
     * edilen il) uyan son 7 günün en yeni depremi. Bildirimdeki zaman ve tekrar kontrolleri
     * uygulanmaz. Uyan yoksa `null`.
     */
    fun latestMatching(earthquakes: List<Earthquake>, settings: UserSettings, nowMillis: Long): EarthquakeAlert? {
        val since = nowMillis - MATCH_WINDOW_MILLIS
        return earthquakes
            .asSequence()
            .filter { it.timeMillis >= since }
            .sortedByDescending { it.timeMillis }
            .mapNotNull { NotificationRuleEvaluator.evaluate(it, settings) }
            .firstOrNull()
    }

    /** Depremin Konumum'a uzaklığı (km); Konumum yoksa `null`. */
    fun distanceKm(home: HomeLocation?, earthquake: Earthquake): Double? =
        home?.let { kmBetween(it, earthquake) }

    private fun kmBetween(home: HomeLocation, earthquake: Earthquake): Double =
        Distance.km(home.latitude, home.longitude, earthquake.latitude, earthquake.longitude)
}
