package com.ilkimeren.sarsinti.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Uygulamayla gelen toplanma alanı dosyası (15b) okunabiliyor ve yalnızca Türkiye'yi kapsıyor. */
class AssemblyAreaAssetsTest {

    // Gradle birim testleri modül klasöründe (app/) çalışır.
    private val areas = AssemblyAreaAssets.parse(File("src/main/assets/assembly_areas.json").readText())

    @Test
    fun `dosya okunuyor`() {
        assertTrue(areas.size > 600)
        assertEquals(areas.size, areas.distinctBy { it.osmKey }.size)
        assertTrue(areas.any { it.name != null })
    }

    @Test
    fun `yalnızca Türkiye sınırları içinde`() {
        assertTrue(areas.all { it.latitude in 35.8..42.11 && it.longitude in 25.6..44.9 })
    }
}
