package com.ilkimeren.sarsinti.util

import org.junit.Assert.assertEquals
import org.junit.Test

class ProvinceSearchTest {

    private val provinces = listOf("Balıkesir", "Bitlis", "Çanakkale", "Gümüşhane", "İzmir", "Muğla", "Muş", "Şanlıurfa")

    @Test
    fun `boş arama tüm listeyi döndürüyor`() {
        assertEquals(provinces, ProvinceSearch.filter(provinces, "  "))
    }

    @Test
    fun `mu yazınca Muğla ve Muş, ardından içinde geçenler`() {
        assertEquals(listOf("Muğla", "Muş", "Gümüşhane"), ProvinceSearch.filter(provinces, "mu"))
    }

    @Test
    fun `Türkçe karakter yazmadan da bulunuyor`() {
        assertEquals(listOf("Muğla"), ProvinceSearch.filter(provinces, "mugla"))
        assertEquals(listOf("Şanlıurfa"), ProvinceSearch.filter(provinces, "sanli"))
        assertEquals(listOf("Çanakkale"), ProvinceSearch.filter(provinces, "canak"))
    }

    @Test
    fun `büyük harf ve noktalı İ fark etmiyor`() {
        assertEquals(listOf("İzmir"), ProvinceSearch.filter(provinces, "IZMIR"))
        assertEquals(listOf("İzmir"), ProvinceSearch.filter(provinces, "izm"))
        assertEquals(listOf("Muğla"), ProvinceSearch.filter(provinces, "MUĞ"))
    }

    @Test
    fun `eşleşme yoksa boş liste`() {
        assertEquals(emptyList<String>(), ProvinceSearch.filter(provinces, "xyz"))
    }
}
