package com.ilkimeren.sarsinti.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class AfadDateTimeTest {

    @Test
    fun `AFAD tarihi UTC olarak okunuyor`() {
        assertEquals(
            Instant.parse("2026-11-28T10:32:52Z").toEpochMilli(),
            AfadDateTime.parseUtc("2026-11-28T10:32:52"),
        )
    }

    @Test
    fun `kesirli saniye kabul ediliyor`() {
        assertEquals(
            Instant.parse("2026-11-28T10:32:52.500Z").toEpochMilli(),
            AfadDateTime.parseUtc("2026-11-28T10:32:52.5"),
        )
    }

    @Test
    fun `geçersiz tarih null`() {
        assertNull(AfadDateTime.parseUtc(""))
        assertNull(AfadDateTime.parseUtc("28.11.2026 10:32"))
    }

    @Test
    fun `istek parametresi UTC ve saniyesiz kesirle yazılıyor`() {
        val millis = Instant.parse("2026-11-21T08:05:09.987Z").toEpochMilli()

        assertEquals("2026-11-21T08:05:09", AfadDateTime.formatUtc(millis))
    }

    @Test
    fun `yazılan değer geri okunabiliyor`() {
        val millis = Instant.parse("2026-01-02T03:04:05Z").toEpochMilli()

        assertEquals(millis, AfadDateTime.parseUtc(AfadDateTime.formatUtc(millis)))
    }
}
