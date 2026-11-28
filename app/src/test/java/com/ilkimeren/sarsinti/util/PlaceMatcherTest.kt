package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.Province
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaceMatcherTest {

    private val ankara = Province("Ankara", 39.92078, 32.85405, listOf("Çankaya", "Gölbaşı", "Keçiören"))
    private val izmir = Province("İzmir", 38.41885, 27.12872, listOf("Karşıyaka", "Seferihisar"))
    private val sanliurfa = Province("Şanlıurfa", 37.15, 38.8, listOf("Eyyübiye"))
    private val provinces = listOf(ankara, izmir, sanliurfa)

    @Test
    fun `Geocoder il adı farklı yazımlarla eşleşiyor`() {
        assertEquals(ankara, PlaceMatcher.matchProvince(provinces, "Ankara"))
        assertEquals(ankara, PlaceMatcher.matchProvince(provinces, "Ankara Province"))
        assertEquals(izmir, PlaceMatcher.matchProvince(provinces, "IZMIR"))
        assertEquals(izmir, PlaceMatcher.matchProvince(provinces, "izmir ili"))
        assertEquals(sanliurfa, PlaceMatcher.matchProvince(provinces, "Sanliurfa"))
    }

    @Test
    fun `ilçe eşleşiyor, eşleşmezse null`() {
        assertEquals("Çankaya", PlaceMatcher.matchDistrict(ankara, "Cankaya"))
        assertEquals("Gölbaşı", PlaceMatcher.matchDistrict(ankara, "Gölbaşı District"))
        assertNull(PlaceMatcher.matchDistrict(ankara, "Kadıköy"))
        assertNull(PlaceMatcher.matchDistrict(ankara, null))
    }

    @Test
    fun `bilinmeyen il null`() {
        assertNull(PlaceMatcher.matchProvince(provinces, "Berlin"))
        assertNull(PlaceMatcher.matchProvince(provinces, ""))
    }

    @Test
    fun `en yakın il merkezi`() {
        // Gölbaşı (Ankara) civarı
        assertEquals(ankara, PlaceMatcher.nearestProvince(provinces, 39.79, 32.80))
        // Seferihisar civarı
        assertEquals(izmir, PlaceMatcher.nearestProvince(provinces, 38.2, 26.84))
    }
}
