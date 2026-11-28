package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.HomeLocation
import com.ilkimeren.sarsinti.data.model.LocationSource
import com.ilkimeren.sarsinti.data.model.StatisticsPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime

class StatisticsCalculatorTest {

    // 28.11.2026 14:20 Türkiye saati (11:20 UTC)
    private val now = Instant.parse("2026-11-28T11:20:00Z").toEpochMilli()
    private fun utc(iso: String) = Instant.parse(iso).toEpochMilli()

    private var nextId = 0
    private fun quake(
        iso: String,
        magnitude: Double,
        province: String? = "Muğla",
        latitude: Double = 37.0,
        longitude: Double = 28.0,
    ) = Earthquake(
        eventId = (nextId++).toString(),
        timeMillis = utc(iso),
        latitude = latitude, longitude = longitude, depthKm = 7.0,
        magnitude = magnitude, magnitudeType = "ML", location = "", province = province, district = null,
    )

    @Test
    fun `7 günlük dönem Türkiye saatiyle ilk günün gece yarısından başlıyor`() {
        // 22.11.2026 00:00 Türkiye = 21.11.2026 21:00 UTC
        assertEquals(utc("2026-11-21T21:00:00Z"), StatisticsCalculator.periodStartMillis(now, StatisticsPeriod.LAST_7_DAYS))
    }

    @Test
    fun `24 saatlik dönem 23 saat önceki saat başından başlıyor`() {
        // Şu anki saat 14:00 (Türkiye) → ilk çubuk dün 15:00 = 12:00 UTC
        assertEquals(utc("2026-11-27T12:00:00Z"), StatisticsCalculator.periodStartMillis(now, StatisticsPeriod.LAST_24_HOURS))
    }

    @Test
    fun `her gün listede, depremsiz günler sıfır`() {
        val stats = StatisticsCalculator.calculate(
            listOf(quake("2026-11-28T08:00:00Z", 2.5), quake("2026-11-28T09:00:00Z", 3.1), quake("2026-11-25T08:00:00Z", 2.2)),
            now, StatisticsPeriod.LAST_7_DAYS,
        )

        assertEquals(7, stats.buckets.size)
        assertEquals(LocalDateTime.of(2026, 11, 22, 0, 0), stats.buckets.first().start)
        assertEquals(listOf(0, 0, 0, 1, 0, 0, 2), stats.buckets.map { it.count })
        assertEquals(3, stats.total)
        assertEquals(3.0 / 7, stats.averagePerBucket, 1e-9)
    }

    @Test
    fun `saatlik çubuklar`() {
        val stats = StatisticsCalculator.calculate(
            listOf(
                quake("2026-11-28T11:05:00Z", 2.1), // 14:05 → son çubuk
                quake("2026-11-28T10:59:00Z", 2.1), // 13:59 → sondan bir önceki
                quake("2026-11-27T11:30:00Z", 2.1), // dün 14:30 → dönem dışı
            ),
            now, StatisticsPeriod.LAST_24_HOURS,
        )

        assertEquals(24, stats.buckets.size)
        assertEquals(LocalDateTime.of(2026, 11, 28, 14, 0), stats.buckets.last().start)
        assertEquals(listOf(1, 1), stats.buckets.takeLast(2).map { it.count })
        assertEquals(2, stats.total)
    }

    @Test
    fun `gün sınırı Türkiye saatine göre`() {
        // 27.11 21:30 UTC = 28.11 00:30 Türkiye → bugüne sayılır
        val stats = StatisticsCalculator.calculate(listOf(quake("2026-11-27T21:30:00Z", 2.4)), now, StatisticsPeriod.LAST_7_DAYS)

        assertEquals(1, stats.buckets.last().count)
    }

    @Test
    fun `dönem dışındaki depremler sayılmıyor`() {
        // 21.11 22:00 Türkiye: 7 günlük dönemin (22.11'den başlar) dışında
        val stats = StatisticsCalculator.calculate(listOf(quake("2026-11-21T19:00:00Z", 4.0)), now, StatisticsPeriod.LAST_7_DAYS)

        assertEquals(0, stats.total)
        assertNull(stats.strongest)
    }

    @Test
    fun `büyüklük dağılımı renk kodu aralıklarıyla`() {
        val stats = StatisticsCalculator.calculate(
            listOf(2.0, 2.9, 3.0, 3.5, 4.2, 5.0, 6.1).map { quake("2026-11-28T08:00:00Z", it) },
            now, StatisticsPeriod.LAST_7_DAYS,
        )

        assertEquals(
            listOf(MagnitudeLevel.MINOR to 2, MagnitudeLevel.LIGHT to 2, MagnitudeLevel.MODERATE to 1, MagnitudeLevel.STRONG to 2),
            stats.magnitudes.map { it.level to it.count },
        )
        assertEquals(6.1, stats.strongest!!.magnitude, 0.0)
    }

    @Test
    fun `en çok deprem olan iller çoktan aza, eşitlikte alfabetik, il bilgisi olmayanlar hariç`() {
        val list = listOf(
            quake("2026-11-28T08:00:00Z", 2.1, "Van"),
            quake("2026-11-28T08:00:00Z", 2.1, "Çanakkale"),
            quake("2026-11-28T08:00:00Z", 2.1, "Muğla"),
            quake("2026-11-28T08:00:00Z", 2.1, "Muğla"),
            quake("2026-11-28T08:00:00Z", 2.1, null),
        )

        val stats = StatisticsCalculator.calculate(list, now, StatisticsPeriod.LAST_7_DAYS, topProvinceCount = 2)

        assertEquals(listOf("Muğla" to 2, "Çanakkale" to 1), stats.topProvinces.map { it.province to it.count })
    }

    @Test
    fun `bölge özeti yalnızca Konumum yarıçapındaki depremleri sayıyor`() {
        val home = HomeLocation(37.0, 28.0, "Muğla", null, LocationSource.LIST)
        val list = listOf(
            quake("2026-11-28T08:00:00Z", 2.4, latitude = 37.05), // ~5,6 km
            quake("2026-11-28T09:00:00Z", 4.2, latitude = 37.5), // ~55,6 km
            quake("2026-11-28T10:00:00Z", 5.5, latitude = 39.0), // ~222 km, dışarıda
        )

        val region = StatisticsCalculator.calculate(list, now, StatisticsPeriod.LAST_7_DAYS, home = home).region!!

        assertEquals(100, region.radiusKm)
        assertEquals(2, region.count)
        assertEquals(4.2, region.strongest!!.earthquake.magnitude, 0.0)
        assertEquals(2.4, region.closest!!.earthquake.magnitude, 0.0)
        assertEquals(5.6, region.closest!!.distanceKm, 0.1)
    }

    @Test
    fun `Konumum yoksa bölge özeti yok`() {
        assertNull(StatisticsCalculator.calculate(listOf(quake("2026-11-28T08:00:00Z", 2.4)), now, StatisticsPeriod.LAST_7_DAYS).region)
    }
}
