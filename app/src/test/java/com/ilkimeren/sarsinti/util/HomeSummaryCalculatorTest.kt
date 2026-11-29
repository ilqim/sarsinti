package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.HomeLocation
import com.ilkimeren.sarsinti.data.model.LocationSource
import com.ilkimeren.sarsinti.data.model.NotificationRule
import com.ilkimeren.sarsinti.data.model.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class HomeSummaryCalculatorTest {

    private val now = Instant.parse("2026-11-29T16:00:00Z").toEpochMilli()
    private val hour = 3_600_000L

    // Ankara (Kızılay)
    private val home = HomeLocation(39.92, 32.85, "Ankara", "Çankaya", LocationSource.LIST)

    private var nextId = 0
    private fun quake(hoursAgo: Double, magnitude: Double, latitude: Double = 39.92, longitude: Double = 32.85) = Earthquake(
        eventId = (nextId++).toString(),
        timeMillis = now - (hoursAgo * hour).toLong(),
        latitude = latitude, longitude = longitude, depthKm = 7.0,
        magnitude = magnitude, magnitudeType = "ML", location = "", province = null, district = null,
    )

    @Test
    fun `en yeni deprem sıradan bağımsız bulunuyor`() {
        val newest = quake(0.5, 2.1)
        assertEquals(newest, HomeSummaryCalculator.latest(listOf(quake(3.0, 4.0), newest, quake(1.0, 2.5))))
        assertNull(HomeSummaryCalculator.latest(emptyList()))
    }

    @Test
    fun `son 24 saat sınırı dahil, öncesi sayılmıyor`() {
        val list = listOf(quake(24.0, 2.0), quake(24.01, 5.0), quake(2.0, 3.0))
        val summary = HomeSummaryCalculator.lastDay(list, home = null, nowMillis = now)
        assertEquals(2, summary.count)
        assertEquals(3.0, summary.strongest!!.magnitude, 0.0)
        assertNull(summary.nearHomeCount)
    }

    @Test
    fun `eşit büyüklükte daha yeni deprem en büyük sayılıyor`() {
        val older = quake(5.0, 4.2)
        val newer = quake(1.0, 4.2)
        assertEquals(newer, HomeSummaryCalculator.lastDay(listOf(older, newer), null, now).strongest)
    }

    @Test
    fun `Konumum'a 100 km içindekiler sayılıyor`() {
        val list = listOf(
            quake(1.0, 2.0), // Ankara merkez
            quake(1.0, 2.0, latitude = 39.60, longitude = 32.90), // ~36 km
            quake(1.0, 2.0, latitude = 41.01, longitude = 28.98), // İstanbul, ~350 km
        )
        assertEquals(2, HomeSummaryCalculator.lastDay(list, home, now).nearHomeCount)
    }

    @Test
    fun `boş listede sayı sıfır ve en büyük yok`() {
        val summary = HomeSummaryCalculator.lastDay(emptyList(), home, now)
        assertEquals(0, summary.count)
        assertNull(summary.strongest)
        assertEquals(0, summary.nearHomeCount)
    }

    private val settings = UserSettings(
        onboardingCompleted = true,
        homeLocation = home,
        notificationRule = NotificationRule(minMagnitude = 4.0, maxDistanceKm = 100),
    )

    @Test
    fun `kurala uyan en yeni deprem seçiliyor, uymayanlar atlanıyor`() {
        val oldMatch = quake(30.0, 4.5)
        val newMatch = quake(10.0, 4.1, latitude = 39.60, longitude = 32.90) // ~36 km
        val list = listOf(
            quake(1.0, 3.5), // küçük
            quake(2.0, 5.0, latitude = 41.01, longitude = 28.98), // uzak
            newMatch,
            oldMatch,
        )
        val match = HomeSummaryCalculator.latestMatching(list, settings, now)!!
        assertEquals(newMatch, match.earthquake)
        assertEquals(AlertReason.NEAR_HOME, match.reason)
    }

    @Test
    fun `takip edilen ildeki deprem uzak olsa da uyuyor`() {
        val istanbul = quake(3.0, 4.0, latitude = 41.01, longitude = 28.98).copy(province = "İstanbul")
        val match = HomeSummaryCalculator.latestMatching(
            listOf(istanbul),
            settings.copy(followedProvinces = setOf("İstanbul")),
            now,
        )!!
        assertEquals(AlertReason.FOLLOWED_PROVINCE, match.reason)
    }

    @Test
    fun `7 günden eski uyan deprem sayılmıyor`() {
        val list = listOf(quake(7 * 24.0 + 1, 5.0))
        assertNull(HomeSummaryCalculator.latestMatching(list, settings, now))
    }

    @Test
    fun `Konumum ve takip edilen il yoksa hiçbir deprem uymuyor`() {
        val list = listOf(quake(1.0, 6.0))
        assertNull(HomeSummaryCalculator.latestMatching(list, settings.copy(homeLocation = null), now))
    }
}
