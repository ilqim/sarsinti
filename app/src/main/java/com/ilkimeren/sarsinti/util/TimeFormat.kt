package com.ilkimeren.sarsinti.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Kullanıcıya her zaman Türkiye saati gösterilir (bağlam 2.1), cihazın saat dilimi ne olursa olsun.
 * Veriler içeride UTC epoch milisaniye olarak tutulur.
 */
object TurkeyTime {

    val ZONE: ZoneId = ZoneId.of("Europe/Istanbul")

    private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss").withZone(ZONE)
    private val dateTimeShortFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZONE)

    /** Ör. `28.11.2026 13:32:52`. Deprem zamanları için. */
    fun formatDateTime(epochMillis: Long): String =
        dateTimeFormatter.format(Instant.ofEpochMilli(epochMillis))

    /** Ör. `28.11.2026 14:20`. "Son güncelleme" gibi saniyenin gerekmediği yerler için. */
    fun formatDateTimeShort(epochMillis: Long): String =
        dateTimeShortFormatter.format(Instant.ofEpochMilli(epochMillis))
}

/** "x dk önce" metninin dilden bağımsız hali; metne `strings.xml` üzerinden çevrilir. */
sealed interface RelativeTime {
    data object JustNow : RelativeTime
    data class Minutes(val value: Long) : RelativeTime
    data class Hours(val value: Long) : RelativeTime
    data class Days(val value: Long) : RelativeTime

    companion object {
        private const val MINUTE = 60_000L
        private const val HOUR = 60 * MINUTE
        private const val DAY = 24 * HOUR

        /**
         * [eventMillis] anının [nowMillis] anına göre ne kadar önce olduğu.
         * Cihaz saati gerideyse (olay "gelecekte" görünürse) [JustNow] döner.
         */
        fun between(eventMillis: Long, nowMillis: Long): RelativeTime {
            val elapsed = nowMillis - eventMillis
            return when {
                elapsed < MINUTE -> JustNow
                elapsed < HOUR -> Minutes(elapsed / MINUTE)
                elapsed < DAY -> Hours(elapsed / HOUR)
                else -> Days(elapsed / DAY)
            }
        }
    }
}
