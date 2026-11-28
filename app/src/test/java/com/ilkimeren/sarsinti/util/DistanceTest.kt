package com.ilkimeren.sarsinti.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class DistanceTest {

    // Kızılay (Ankara) ve Taksim (İstanbul)
    private val ankaraLat = 39.9208
    private val ankaraLon = 32.8541
    private val istanbulLat = 41.0370
    private val istanbulLon = 28.9850

    @Test
    fun `aynı nokta sıfır km`() {
        assertEquals(0.0, Distance.km(ankaraLat, ankaraLon, ankaraLat, ankaraLon), 1e-9)
    }

    @Test
    fun `Ankara - İstanbul kuş uçuşu yaklaşık 350 km`() {
        // Bilinen kuş uçuşu mesafe ~350 km
        val km = Distance.km(ankaraLat, ankaraLon, istanbulLat, istanbulLon)

        assertEquals(350.0, km, 5.0)
    }

    @Test
    fun `mesafe yönden bağımsız`() {
        assertEquals(
            Distance.km(ankaraLat, ankaraLon, istanbulLat, istanbulLon),
            Distance.km(istanbulLat, istanbulLon, ankaraLat, ankaraLon),
            1e-9,
        )
    }

    @Test
    fun `bir enlem derecesi yaklaşık 111 km`() {
        assertEquals(111.19, Distance.km(39.0, 35.0, 40.0, 35.0), 0.05)
    }

    @Test
    fun `sınırlayıcı kutu yarıçap içindeki her noktayı kapsıyor`() {
        val radiusKm = 50.0
        val bounds = Distance.boundsAround(ankaraLat, ankaraLon, radiusKm)

        // Daire üzerindeki noktalar (yarıçapın hemen içi), her 10 derecede bir
        for (deg in 0 until 360 step 10) {
            val bearing = Math.toRadians(deg.toDouble())
            val (lat, lon) = destination(ankaraLat, ankaraLon, radiusKm * 0.999, bearing)
            assertTrue("$deg° yönündeki nokta kutunun dışında", bounds.contains(lat, lon))
        }
    }

    @Test
    fun `sınırlayıcı kutu gereksiz büyük değil`() {
        val bounds = Distance.boundsAround(ankaraLat, ankaraLon, 50.0)

        // Enlem farkı ~0.45°, boylam farkı ~0.59° (39,9° enleminde)
        assertEquals(0.45, bounds.maxLatitude - ankaraLat, 0.01)
        assertTrue(bounds.maxLongitude - ankaraLon < 0.62)
    }

    /** Başlangıç noktasından [bearing] yönünde [km] gidilince varılan nokta (küresel formül). */
    private fun destination(lat: Double, lon: Double, km: Double, bearing: Double): Pair<Double, Double> {
        val d = km / Distance.EARTH_RADIUS_KM
        val lat1 = Math.toRadians(lat)
        val lon1 = Math.toRadians(lon)
        val lat2 = kotlin.math.asin(sin(lat1) * cos(d) + cos(lat1) * sin(d) * cos(bearing))
        val lon2 = lon1 + kotlin.math.atan2(sin(bearing) * sin(d) * cos(lat1), cos(d) - sin(lat1) * sin(lat2))
        return Math.toDegrees(lat2) to Math.toDegrees(lon2)
    }
}
