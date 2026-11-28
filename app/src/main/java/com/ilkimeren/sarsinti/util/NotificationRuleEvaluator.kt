package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.UserSettings

/** Bir depremin neden bildirileceği. */
enum class AlertReason {
    /** Konumum'a kuraldaki uzaklık içinde. */
    NEAR_HOME,

    /** Takip edilen bir ilde (uzaklıktan bağımsız). */
    FOLLOWED_PROVINCE,
}

/** Bildirilecek deprem; [distanceKm] Konumum yoksa `null`. */
data class EarthquakeAlert(
    val earthquake: Earthquake,
    val reason: AlertReason,
    val distanceKm: Double?,
)

/**
 * Hangi depremlerin bildirileceğine karar verir (bağlam 3.6). Saf Kotlin, birim testli; hem
 * WorkManager yolu (07) hem FCM yolu (13) bunu kullanır. Kurallar:
 * - Büyüklük en az kuraldaki değer olmalı (takip edilen iller için de).
 * - Konumum'a kuraldaki uzaklık içinde **ya da** takip edilen bir ilde olmalı.
 * - Deprem, bildirimlerin başladığı andan ([UserSettings.alertsSinceMillis]) sonra ve en çok
 *   [MAX_AGE_MILLIS] önce olmalı (telefon uzun süre çevrimdışı kalınca eski depremler bildirilmez).
 * - Daha önce bildirilmemiş olmalı.
 */
object NotificationRuleEvaluator {

    /** Bundan eski depremler bildirilmez: 3 saat. */
    const val MAX_AGE_MILLIS: Long = 3L * 60 * 60 * 1000

    /** Bildirilecek depremler, en yenisi önce. İlk açılış tamamlanmadıysa boş. */
    fun select(
        earthquakes: List<Earthquake>,
        settings: UserSettings,
        alreadyNotified: Set<String>,
        nowMillis: Long,
    ): List<EarthquakeAlert> {
        if (!settings.onboardingCompleted) return emptyList()
        val notBefore = maxOf(settings.alertsSinceMillis, nowMillis - MAX_AGE_MILLIS)
        return earthquakes
            .asSequence()
            .filter { it.eventId !in alreadyNotified }
            .filter { it.timeMillis >= notBefore }
            .mapNotNull { evaluate(it, settings) }
            .sortedByDescending { it.earthquake.timeMillis }
            .toList()
    }

    /** Tek bir deprem kurala uyuyorsa bildirimi, uymuyorsa `null`. Zaman ve tekrar kontrolü yapmaz. */
    fun evaluate(earthquake: Earthquake, settings: UserSettings): EarthquakeAlert? {
        val rule = settings.notificationRule
        // Kayan nokta hatası (ör. 3.9999) M4 kuralını kaçırmasın.
        if (earthquake.magnitude + MAGNITUDE_EPSILON < rule.minMagnitude) return null
        val home = settings.homeLocation
        val distanceKm = home?.let {
            Distance.km(it.latitude, it.longitude, earthquake.latitude, earthquake.longitude)
        }
        return when {
            distanceKm != null && distanceKm <= rule.maxDistanceKm ->
                EarthquakeAlert(earthquake, AlertReason.NEAR_HOME, distanceKm)
            earthquake.province != null && earthquake.province in settings.followedProvinces ->
                EarthquakeAlert(earthquake, AlertReason.FOLLOWED_PROVINCE, distanceKm)
            else -> null
        }
    }

    private const val MAGNITUDE_EPSILON = 1e-6
}
