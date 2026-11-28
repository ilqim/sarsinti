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
    fun `tarih seçenekleri 24 saat ve 7 gün`() {
        assertEquals(listOf(day, 7 * day), TimeRange.entries.map { it.durationMillis })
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
            timeRange = TimeRange.LAST_24_HOURS,
            magnitude = MagnitudeFilter.M3_PLUS,
            province = "Muğla",
        )

        assertEquals(EarthquakeQuery(now - day, 3.0, "Muğla"), filter.toQuery(now))
        assertFalse(filter.isDefault)
        assertEquals(3, filter.activeCount)
    }

    @Test
    fun `son 24 saat sorgusu şimdiye göre kayıyor`() {
        val filter = EarthquakeFilter(timeRange = TimeRange.LAST_24_HOURS)
        val oneMinuteLater = now + 60_000

        assertEquals(oneMinuteLater - day, filter.toQuery(oneMinuteLater).sinceMillis)
    }

    @Test
    fun `uzaklık filtresi Konumum varsa daireye çevriliyor`() {
        val home = HomeLocation(39.9, 32.8, "Ankara", null, LocationSource.LIST)
        val filter = EarthquakeFilter(maxDistanceKm = 100)

        assertEquals(DistanceArea(39.9, 32.8, 100.0), filter.toQuery(now, home).area)
        assertEquals(1, filter.activeCount)
    }

    @Test
    fun `Konumum yoksa uzaklık filtresi yok sayılıyor`() {
        assertNull(EarthquakeFilter(maxDistanceKm = 100).toQuery(now).area)
        assertNull(EarthquakeFilter().toQuery(now, HomeLocation(39.9, 32.8, null, null, LocationSource.MAP)).area)
    }
}
