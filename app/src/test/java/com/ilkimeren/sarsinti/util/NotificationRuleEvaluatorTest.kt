package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.HomeLocation
import com.ilkimeren.sarsinti.data.model.LocationSource
import com.ilkimeren.sarsinti.data.model.NotificationRule
import com.ilkimeren.sarsinti.data.model.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationRuleEvaluatorTest {

    private val now = 1_795_864_980_000L
    private val minute = 60_000L

    // Ankara merkez; kural: 100 km içinde M4+
    private val settings = UserSettings(
        onboardingCompleted = true,
        homeLocation = HomeLocation(39.92, 32.85, "Ankara", "Çankaya", LocationSource.LIST),
        notificationRule = NotificationRule(minMagnitude = 4.0, maxDistanceKm = 100),
        followedProvinces = setOf("İzmir"),
        alertsSinceMillis = now - 60 * minute,
    )

    private fun quake(
        id: String,
        magnitude: Double,
        latitude: Double = 39.92,
        longitude: Double = 32.85,
        province: String? = "Ankara",
        minutesAgo: Long = 5,
    ) = Earthquake(id, now - minutesAgo * minute, latitude, longitude, 7.0, magnitude, "ML", "", province, null)

    @Test
    fun `yakındaki ve yeterince büyük deprem bildiriliyor`() {
        val alert = NotificationRuleEvaluator.evaluate(quake("1", 4.2, latitude = 40.1), settings)!!
        assertEquals(AlertReason.NEAR_HOME, alert.reason)
        assertEquals(20.0, alert.distanceKm!!, 1.0)
    }

    @Test
    fun `sınırdaki büyüklük bildiriliyor, altı bildirilmiyor`() {
        assertTrue(NotificationRuleEvaluator.evaluate(quake("1", 4.0), settings) != null)
        assertNull(NotificationRuleEvaluator.evaluate(quake("2", 3.9), settings))
    }

    @Test
    fun `uzaktaki deprem bildirilmiyor`() {
        // ~222 km kuzey
        assertNull(NotificationRuleEvaluator.evaluate(quake("1", 5.0, latitude = 41.92, province = "Kastamonu"), settings))
    }

    @Test
    fun `takip edilen ildeki deprem uzaklıktan bağımsız bildiriliyor ama büyüklük kuralı geçerli`() {
        val izmir = quake("1", 4.5, latitude = 38.42, longitude = 27.14, province = "İzmir")
        val alert = NotificationRuleEvaluator.evaluate(izmir, settings)!!
        assertEquals(AlertReason.FOLLOWED_PROVINCE, alert.reason)
        assertTrue(alert.distanceKm!! > 400)
        assertNull(NotificationRuleEvaluator.evaluate(izmir.copy(magnitude = 3.5), settings))
    }

    @Test
    fun `Konumum yoksa yalnızca takip edilen iller bildiriliyor`() {
        val noHome = settings.copy(homeLocation = null)
        assertNull(NotificationRuleEvaluator.evaluate(quake("1", 5.0), noHome))
        val alert = NotificationRuleEvaluator.evaluate(quake("2", 5.0, province = "İzmir"), noHome)!!
        assertNull(alert.distanceKm)
    }

    @Test
    fun `daha önce bildirilen, eski ve başlangıçtan önceki depremler seçilmiyor ve en yeni önce geliyor`() {
        val list = listOf(
            quake("old", 4.5, minutesAgo = 4 * 60), // 3 saatten eski
            quake("beforeStart", 4.5, minutesAgo = 90), // alertsSince'ten (60 dk) önce
            quake("done", 4.5, minutesAgo = 10), // zaten bildirildi
            quake("a", 4.5, minutesAgo = 20),
            quake("b", 4.1, minutesAgo = 2),
            quake("small", 3.0, minutesAgo = 1),
        )
        val selected = NotificationRuleEvaluator.select(list, settings, alreadyNotified = setOf("done"), nowMillis = now)
        assertEquals(listOf("b", "a"), selected.map { it.earthquake.eventId })
    }

    @Test
    fun `ilk açılış tamamlanmadıysa hiçbir şey bildirilmiyor`() {
        val selected = NotificationRuleEvaluator.select(
            listOf(quake("1", 6.0)),
            settings.copy(onboardingCompleted = false),
            emptySet(),
            now,
        )
        assertTrue(selected.isEmpty())
    }
}
