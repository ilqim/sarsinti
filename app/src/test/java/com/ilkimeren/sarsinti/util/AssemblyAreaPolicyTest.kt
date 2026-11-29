package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.AssemblyArea
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AssemblyAreaPolicyTest {

    @Test
    fun `sorgu üç türü ve yarıçapı içerir`() {
        val q = AssemblyAreaPolicy.query(39.92, 32.85, 3000)
        assertTrue(q.startsWith("[out:json]"))
        assertTrue(q.contains("node[\"emergency\"=\"assembly_point\"](around:3000,39.92000,32.85000)"))
        assertTrue(q.contains("way["))
        assertTrue(q.contains("relation["))
        assertTrue(q.endsWith("out center tags;"))
    }

    @Test
    fun `önbellek anahtarı yakın noktaları birleştirir`() {
        assertEquals(AssemblyAreaPolicy.cacheKey(39.9201, 32.8501, 3000), AssemblyAreaPolicy.cacheKey(39.9249, 32.8549, 3000))
        assertEquals("39.92,32.85,3000", AssemblyAreaPolicy.cacheKey(39.9201, 32.8501, 3000))
        assertFalse(AssemblyAreaPolicy.cacheKey(39.92, 32.85, 3000) == AssemblyAreaPolicy.cacheKey(39.92, 32.85, 10000))
    }

    @Test
    fun `7 günlük önbellek`() {
        val day = 24L * 60 * 60 * 1000
        assertTrue(AssemblyAreaPolicy.isFresh(0, 7 * day))
        assertFalse(AssemblyAreaPolicy.isFresh(0, 7 * day + 1))
    }

    @Test
    fun `ad seçimi`() {
        assertEquals("Kuğulu Park", AssemblyAreaPolicy.displayName(mapOf("name" to "Kugulu Park", "name:tr" to "Kuğulu Park")))
        assertEquals("Park", AssemblyAreaPolicy.displayName(mapOf("name" to " Park ")))
        assertNull(AssemblyAreaPolicy.displayName(mapOf("name" to "  ", "emergency" to "assembly_point")))
    }

    @Test
    fun `en yakınlar sıralı, yarıçap içinde, tekrarsız`() {
        val areas = listOf(
            AssemblyArea("node/1", "Uzak", 39.95, 32.85), // ~3,3 km
            AssemblyArea("node/2", "Yakın", 39.921, 32.85), // ~0,1 km
            AssemblyArea("way/3", "Orta", 39.93, 32.85), // ~1,1 km
            AssemblyArea("node/2", "Yakın", 39.921, 32.85),
        )
        val result = AssemblyAreaPolicy.nearest(areas, 39.92, 32.85, 3.0)
        assertEquals(listOf("Yakın", "Orta"), result.map { it.area.name })
        assertTrue(result[0].distanceKm < 0.2)
    }

    @Test
    fun `yol tarifi adresleri`() {
        assertEquals(
            "geo:39.92000,32.85000?q=39.92000,32.85000(K%C4%B1z%C4%B1lay%20Park%C4%B1%20A)",
            AssemblyAreaPolicy.geoUri(39.92, 32.85, "Kızılay Parkı (A)"),
        )
        assertEquals(
            "https://www.google.com/maps/dir/?api=1&destination=39.92000,32.85000",
            AssemblyAreaPolicy.directionsUrl(39.92, 32.85),
        )
    }

    @Test
    fun `metre yuvarlama`() {
        assertEquals(850, AssemblyAreaPolicy.roundedMeters(0.8493))
        assertEquals(10, AssemblyAreaPolicy.roundedMeters(0.001))
        assertEquals(120, AssemblyAreaPolicy.roundedMeters(0.116))
    }

    @Test
    fun `arama önce 3 km, yoksa 10 km`() {
        val near = AssemblyArea("node/1", "Yakın", 39.93, 32.85) // ~1,1 km
        val far = AssemblyArea("node/2", "Uzak", 39.98, 32.85) // ~6,7 km
        val tooFar = AssemblyArea("node/3", "Çok uzak", 40.10, 32.85) // ~20 km

        val first = AssemblyAreaPolicy.search(listOf(far, near, tooFar), 39.92, 32.85)
        assertEquals(3_000, first.radiusMeters)
        assertEquals(listOf("Yakın"), first.areas.map { it.area.name })

        val second = AssemblyAreaPolicy.search(listOf(far, tooFar), 39.92, 32.85)
        assertEquals(10_000, second.radiusMeters)
        assertEquals(listOf("Uzak"), second.areas.map { it.area.name })

        val none = AssemblyAreaPolicy.search(listOf(tooFar), 39.92, 32.85)
        assertEquals(10_000, none.radiusMeters)
        assertTrue(none.areas.isEmpty())
    }

    @Test
    fun `aynı alan iki kaynakta varsa ilk gelen kullanılır`() {
        val cached = AssemblyArea("node/1", "Yeni ad", 39.93, 32.85)
        val bundled = AssemblyArea("node/1", "Eski ad", 39.93, 32.85)
        val result = AssemblyAreaPolicy.search(listOf(cached, bundled), 39.92, 32.85)
        assertEquals(listOf("Yeni ad"), result.areas.map { it.area.name })
    }
}
