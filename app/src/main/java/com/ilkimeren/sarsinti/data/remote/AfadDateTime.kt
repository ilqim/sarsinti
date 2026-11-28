package com.ilkimeren.sarsinti.data.remote

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/**
 * AFAD'ın tarih biçimi: saat dilimi bilgisi olmayan `2026-11-28T10:32:52`, **UTC**.
 *
 * UTC olduğu Oturum 02'de doğrulandı: aynı Milas ML 3.4 depremi AFAD'da 04:16:01,
 * Kandilli'de (Türkiye saati) 07:16:01 görünüyor.
 */
object AfadDateTime {

    private val queryFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")

    /** AFAD'daki tarih metnini epoch milisaniyeye çevirir; geçersizse `null`. Kesirli saniye de kabul edilir. */
    fun parseUtc(value: String): Long? = try {
        LocalDateTime.parse(value.trim()).toInstant(ZoneOffset.UTC).toEpochMilli()
    } catch (e: DateTimeParseException) {
        null
    }

    /** İstek parametresi (`start`, `end`) için epoch milisaniyeyi AFAD biçimine çevirir. */
    fun formatUtc(epochMillis: Long): String =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis).truncatedTo(ChronoUnit.SECONDS), ZoneOffset.UTC)
            .format(queryFormatter)
}
