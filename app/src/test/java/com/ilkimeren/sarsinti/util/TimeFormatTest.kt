package com.ilkimeren.sarsinti.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class TimeFormatTest {

    private fun utc(iso: String): Long = Instant.parse(iso).toEpochMilli()

    @Test
    fun `UTC zamanı Türkiye saatine çevriliyor`() {
        // AFAD 10:32:52 (UTC) → Türkiye 13:32:52
        assertEquals("28.11.2026 13:32:52", TurkeyTime.formatDateTime(utc("2026-11-28T10:32:52Z")))
    }

    @Test
    fun `gece yarısını geçen saat ertesi güne düşüyor`() {
        assertEquals("29.11.2026 01:30:00", TurkeyTime.formatDateTime(utc("2026-11-28T22:30:00Z")))
    }

    @Test
    fun `yaz aylarında da UTC+3`() {
        // Türkiye 2016'dan beri yaz saati uygulamıyor.
        assertEquals("15.07.2026 15:00", TurkeyTime.formatDateTimeShort(utc("2026-07-15T12:00:00Z")))
    }

    @Test
    fun `göreli zaman sınırları`() {
        val now = utc("2026-11-28T11:23:00Z")
        val minute = 60_000L
        val hour = 60 * minute
        val day = 24 * hour

        assertEquals(RelativeTime.JustNow, RelativeTime.between(now - 59_999, now))
        assertEquals(RelativeTime.Minutes(1), RelativeTime.between(now - minute, now))
        assertEquals(RelativeTime.Minutes(59), RelativeTime.between(now - hour + 1, now))
        assertEquals(RelativeTime.Hours(1), RelativeTime.between(now - hour, now))
        assertEquals(RelativeTime.Hours(23), RelativeTime.between(now - day + 1, now))
        assertEquals(RelativeTime.Days(1), RelativeTime.between(now - day, now))
        assertEquals(RelativeTime.Days(7), RelativeTime.between(now - 7 * day - hour, now))
    }

    @Test
    fun `cihaz saati gerideyse az önce`() {
        val now = utc("2026-11-28T11:23:00Z")

        assertEquals(RelativeTime.JustNow, RelativeTime.between(now + 5 * 60_000, now))
    }

    @Test
    fun `gün ve ay Türkçe kısa adla`() {
        assertEquals("28 Kas", TurkeyTime.formatDayMonth(LocalDate.of(2026, 11, 28)))
        assertEquals("1 Şub", TurkeyTime.formatDayMonth(LocalDate.of(2026, 2, 1)))
    }
}
