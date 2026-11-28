package com.ilkimeren.sarsinti.data.model

import com.ilkimeren.sarsinti.util.MagnitudeLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EarthquakeFilterTest {

    private val now = 1_795_864_980_000L
    private val day = 24 * 60 * 60 * 1000L

    @Test
    fun `varsayılan görünüm son 7 gün, M2 ve üzeri, tüm iller`() {
        val query = EarthquakeFilter().toQuery(now)

        assertEquals(now - 7 * day, query.sinceMillis)
        assertEquals(2.0, query.minMagnitude, 0.0)
        assertNull(query.province)
        assertTrue(EarthquakeFilter().isDefault)
        assertEquals(0, EarthquakeFilter().activeCount)
    }

    @Test
    fun `tarih seçenekleri 24 saat, 7 gün ve 30 gün`() {
        assertEquals(listOf(day, 7 * day, 30 * day), TimeRange.entries.map { it.durationMillis })
    }

    @Test
    fun `büyüklük filtreleri renk kodu sınırlarıyla aynı`() {
        assertEquals(listOf(2.0, 3.0, 4.0, 5.0), MagnitudeFilter.entries.map { it.minMagnitude })
        // M3+, M4+, M5+ sınırı tam olarak bir renk seviyesinin başlangıcı
        assertEquals(MagnitudeLevel.LIGHT, MagnitudeLevel.from(MagnitudeFilter.M3_PLUS.minMagnitude))
        assertEquals(MagnitudeLevel.MODERATE, MagnitudeLevel.from(MagnitudeFilter.M4_PLUS.minMagnitude))
        assertEquals(MagnitudeLevel.STRONG, MagnitudeLevel.from(MagnitudeFilter.M5_PLUS.minMagnitude))
    }

    @Test
    fun `tarih, büyüklük ve il birlikte sorguya geçiyor`() {
        val filter = EarthquakeFilter(
            timeRange = TimeRange.LAST_30_DAYS,
            magnitude = MagnitudeFilter.M3_PLUS,
            province = "Muğla",
        )

        assertEquals(EarthquakeQuery(now - 30 * day, 3.0, "Muğla"), filter.toQuery(now))
        assertFalse(filter.isDefault)
        assertEquals(3, filter.activeCount)
    }

    @Test
    fun `son 24 saat sorgusu şimdiye göre kayıyor`() {
        val filter = EarthquakeFilter(timeRange = TimeRange.LAST_24_HOURS)
        val oneMinuteLater = now + 60_000

        assertEquals(oneMinuteLater - day, filter.toQuery(oneMinuteLater).sinceMillis)
    }
}
