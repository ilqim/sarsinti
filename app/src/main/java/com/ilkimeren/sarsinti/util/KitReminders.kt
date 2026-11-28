package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.ExpiryStatus

/**
 * Çanta hatırlatmalarının saf mantığı (09). Saf Kotlin, birim testli.
 *
 * - Son kullanma: 30 gün kala "yaklaşıyor", günü geçince "geçti". Bildirim üç aşamada bir kez
 *   gönderilir: 30 gün kala, 7 gün kala, tarih geçince. Gönderilen son aşama maddeyle birlikte
 *   saklanır; tarih değişince sıfırlanır.
 * - Genel kontrol: AFAD'ın önerisine göre 6 ayda bir "Çantanızı kontrol ediniz".
 */
object KitReminders {

    const val SOON_DAYS = 30L
    const val LAST_WEEK_DAYS = 7L

    /** Çanta kontrolü aralığı (≈ 6 ay). */
    const val CHECK_INTERVAL_DAYS = 182L
    private const val DAY_MILLIS = 24L * 60 * 60 * 1000

    /** Bildirim aşamaları; büyüdükçe daha acil. */
    const val STAGE_NONE = 0
    const val STAGE_30_DAYS = 1
    const val STAGE_7_DAYS = 2
    const val STAGE_EXPIRED = 3

    fun status(expiryEpochDay: Long?, todayEpochDay: Long): ExpiryStatus = when {
        expiryEpochDay == null -> ExpiryStatus.OK
        expiryEpochDay < todayEpochDay -> ExpiryStatus.EXPIRED
        expiryEpochDay - todayEpochDay <= SOON_DAYS -> ExpiryStatus.SOON
        else -> ExpiryStatus.OK
    }

    /** Bugün hangi aşamada olunmalı (tarih yoksa ya da 30 günden fazla varsa [STAGE_NONE]). */
    fun stageFor(expiryEpochDay: Long?, todayEpochDay: Long): Int {
        if (expiryEpochDay == null) return STAGE_NONE
        val daysLeft = expiryEpochDay - todayEpochDay
        return when {
            daysLeft < 0 -> STAGE_EXPIRED
            daysLeft <= LAST_WEEK_DAYS -> STAGE_7_DAYS
            daysLeft <= SOON_DAYS -> STAGE_30_DAYS
            else -> STAGE_NONE
        }
    }

    /**
     * Bildirim gönderilmesi gereken aşama; gerekmiyorsa `null`. Daha önce aynı ya da daha acil
     * bir aşama bildirildiyse tekrar gönderilmez (ör. tarih 5 gün sonraya girildiyse yalnızca
     * "7 gün" bildirimi gider, ardından "30 gün" gitmez).
     */
    fun dueStage(expiryEpochDay: Long?, todayEpochDay: Long, notifiedStage: Int): Int? {
        val stage = stageFor(expiryEpochDay, todayEpochDay)
        return if (stage > notifiedStage) stage else null
    }

    /**
     * Genel kontrol hatırlatması zamanı geldi mi? [lastCheckedMillis]: kullanıcının en son
     * "Kontrol ettim" dediği an (yoksa hane bilgilerinin girildiği an). Aynı dönem için bir kez.
     */
    fun isCheckReminderDue(lastCheckedMillis: Long?, reminderSentMillis: Long?, nowMillis: Long): Boolean {
        if (lastCheckedMillis == null) return false
        if (nowMillis - lastCheckedMillis < CHECK_INTERVAL_DAYS * DAY_MILLIS) return false
        return reminderSentMillis == null || reminderSentMillis < lastCheckedMillis
    }
}
