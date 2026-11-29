package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.FeltEligibility
import com.ilkimeren.sarsinti.data.model.UserSettings

/**
 * Kim "Hissettiniz mi?" yanıtı verebilir (bağlam 3.7): deprem en çok [WINDOW_MILLIS] önce olmalı,
 * Konumum seçilmiş olmalı ve deprem bildirim kuralına uymalı **ya da** Konumum'a [MAX_DISTANCE_KM] içinde olmalı.
 */
object FeltEligibilityChecker {

    /** Yanıt penceresi: 24 saat. */
    const val WINDOW_MILLIS: Long = 24L * 60 * 60 * 1000

    /** Kurala uymasa da bu uzaklık içindeki depremlere yanıt verilebilir. */
    const val MAX_DISTANCE_KM: Double = 200.0

    fun check(earthquake: Earthquake, settings: UserSettings, nowMillis: Long): FeltEligibility {
        val home = settings.homeLocation ?: return FeltEligibility.NO_HOME
        if (nowMillis - earthquake.timeMillis > WINDOW_MILLIS) return FeltEligibility.TOO_OLD
        if (NotificationRuleEvaluator.evaluate(earthquake, settings) != null) return FeltEligibility.ELIGIBLE
        val distanceKm = Distance.km(home.latitude, home.longitude, earthquake.latitude, earthquake.longitude)
        return if (distanceKm <= MAX_DISTANCE_KM) FeltEligibility.ELIGIBLE else FeltEligibility.TOO_FAR
    }
}
