package com.ilkimeren.sarsinti.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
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

    private val dayMonthFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("tr"))

    /** Ör. `28 Kas`. İstatistik grafiklerindeki gün etiketleri için. */
    fun formatDayMonth(date: LocalDate): String = dayMonthFormatter.format(date)

    private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    /** Ör. `12.03.2027`. Son kullanma tarihleri için (`LocalDate.toEpochDay`). */
    fun formatEpochDay(epochDay: Long): String = dateFormatter.format(LocalDate.ofEpochDay(epochDay))

    /** Ör. `28.11.2026`. Türkiye saatiyle gün. */
    fun formatDate(epochMillis: Long): String = dateFormatter.format(Instant.ofEpochMilli(epochMillis).atZone(ZONE))

    /** Türkiye saatiyle bugünün `LocalDate.toEpochDay` değeri. */
    fun todayEpochDay(nowMillis: Long): Long = Instant.ofEpochMilli(nowMillis).atZone(ZONE).toLocalDate().toEpochDay()

    private val hourFormatter = DateTimeFormatter.ofPattern("HH:mm")

    /** Ör. `14:00`. Saatlik grafik etiketleri için (Türkiye saatiyle yerel zaman). */
    fun formatHour(time: LocalDateTime): String = hourFormatter.format(time)

    private val clockFormatter = DateTimeFormatter.ofPattern("HH:mm").withZone(ZONE)
    private val dayMonthClockFormatter = DateTimeFormatter.ofPattern("dd.MM HH:mm").withZone(ZONE)

    /**
     * Widget ve Ana Sayfa (16): bugünse yalnızca saat (`14:32`), değilse gün ve saat (`28.11 14:32`).
     * Widget kendiliğinden yenilenmediği için "x dk önce" yerine kullanılır.
     */
    fun formatClock(epochMillis: Long, nowMillis: Long): String {
        val instant = Instant.ofEpochMilli(epochMillis)
        val sameDay = instant.atZone(ZONE).toLocalDate() == Instant.ofEpochMilli(nowMillis).atZone(ZONE).toLocalDate()
        return (if (sameDay) clockFormatter else dayMonthClockFormatter).format(instant)
    }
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
