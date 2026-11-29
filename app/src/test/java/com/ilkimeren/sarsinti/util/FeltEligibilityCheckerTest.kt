package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.FeltEligibility
import com.ilkimeren.sarsinti.data.model.HomeLocation
import com.ilkimeren.sarsinti.data.model.LocationSource
import com.ilkimeren.sarsinti.data.model.NotificationRule
import com.ilkimeren.sarsinti.data.model.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class FeltEligibilityCheckerTest {

    private val now = 1_800_000_000_000L
    private val hour = 60L * 60 * 1000

    // Ankara Kızılay
    private val home = HomeLocation(39.92, 32.85, "Ankara", "Çankaya", LocationSource.LIST)
    private val settings = UserSettings(
        homeLocation = home,
        notificationRule = NotificationRule(minMagnitude = 4.0, maxDistanceKm = 100),
    )

    private fun quake(lat: Double, lon: Double, mag: Double, ageMillis: Long = hour, province: String? = null) =
        Earthquake("e", now - ageMillis, lat, lon, 7.0, mag, "ML", "", province, null)

    @Test
    fun `Konumum yoksa yanıt verilemez`() {
        assertEquals(
            FeltEligibility.NO_HOME,
            FeltEligibilityChecker.check(quake(39.9, 32.8, 5.0), settings.copy(homeLocation = null), now),
        )
    }

    @Test
    fun `24 saatten eski deprem`() {
        assertEquals(FeltEligibility.TOO_OLD, FeltEligibilityChecker.check(quake(39.9, 32.8, 5.0, 25 * hour), settings, now))
        assertEquals(FeltEligibility.ELIGIBLE, FeltEligibilityChecker.check(quake(39.9, 32.8, 5.0, 23 * hour), settings, now))
    }

    @Test
    fun `kurala uymayan küçük deprem 200 km içindeyse yanıt verilebilir`() {
        // Kırıkkale, ~60 km, M2,5 (kural M4)
        assertEquals(FeltEligibility.ELIGIBLE, FeltEligibilityChecker.check(quake(39.85, 33.51, 2.5), settings, now))
    }

    @Test
    fun `uzak ve kurala uymayan deprem`() {
        // İzmir, ~500 km
        assertEquals(FeltEligibility.TOO_FAR, FeltEligibilityChecker.check(quake(38.42, 27.14, 4.5), settings, now))
    }

    @Test
    fun `takip edilen ildeki uzak deprem kurala uyduğu için yanıt verilebilir`() {
        val following = settings.copy(followedProvinces = setOf("İzmir"))
        assertEquals(
            FeltEligibility.ELIGIBLE,
            FeltEligibilityChecker.check(quake(38.42, 27.14, 4.5, province = "İzmir"), following, now),
        )
    }

    @Test
    fun `en yeni uygun deprem seçilir`() {
        val near = quake(39.9, 32.8, 4.5, ageMillis = 3 * hour)
        val newerFar = quake(38.42, 27.14, 4.5, ageMillis = hour)
        val newestNear = quake(39.85, 33.51, 2.5, ageMillis = 30 * 60 * 1000L).copy(eventId = "yeni")
        val old = quake(39.9, 32.8, 5.0, ageMillis = 30 * hour)
        assertEquals("yeni", FeltEligibilityChecker.latestEligible(listOf(near, newerFar, newestNear, old), settings, now)?.eventId)
        assertEquals(null, FeltEligibilityChecker.latestEligible(listOf(newerFar, old), settings, now))
    }

    @Test
    fun `deprem etiketi`() {
        val e = Earthquake("e", 0, 0.0, 0.0, 7.0, 4.56, "ML", "Gölbaşı (Ankara)", "Ankara", "Gölbaşı")
        assertEquals("M4.6 · Gölbaşı, Ankara", FeltEligibilityChecker.label(e))
        assertEquals("M3.0 · Ege Denizi", FeltEligibilityChecker.label(e.copy(magnitude = 3.0, province = null, district = null, location = "Ege Denizi")))
    }
}
