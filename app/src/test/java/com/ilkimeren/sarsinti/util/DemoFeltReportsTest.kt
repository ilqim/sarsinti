package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.Province
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DemoFeltReportsTest {

    private val ankara = Province("Ankara", 39.92, 32.85, listOf("Çankaya", "Keçiören", "Sincan", "Polatlı", "Gölbaşı"))

    private fun quake(mag: Double, district: String? = "Gölbaşı") =
        Earthquake("e", 0L, 39.78, 32.8, 7.0, mag, "ML", "", "Ankara", district)

    @Test
    fun `kayıtlar demo işaretli ve kurallara uygun`() {
        val reports = DemoFeltReports.generate(quake(4.5), ankara, Random(1))
        assertEquals(DemoFeltReports.REPORT_COUNT, reports.size)
        assertEquals(reports.size, reports.map { it.uid }.toSet().size)
        reports.forEach { r ->
            assertTrue(r.isDemo)
            assertEquals("Ankara", r.province)
            assertTrue(r.district in ankara.districts)
            if (r.felt) assertTrue(r.intensity in 1..5) else assertEquals(null, r.intensity)
        }
    }

    @Test
    fun `merkez üssünün ilçesi en çok hissedilenler arasında`() {
        val summary = FeltSummaryCalculator.summarize(DemoFeltReports.generate(quake(5.0), ankara, Random(7)))
        assertTrue(summary.mostFelt.any { it.district == "Gölbaşı" } || summary.districts.first().district == "Gölbaşı")
    }

    @Test
    fun `büyük depremde ortalama şiddet daha yüksek`() {
        fun avg(mag: Double) = DemoFeltReports.generate(quake(mag), ankara, Random(3))
            .mapNotNull { it.intensity }.average()
        assertTrue(avg(5.5) > avg(3.0))
    }

    @Test
    fun `ilçesi olmayan ilde kayıt üretilmez`() {
        assertTrue(DemoFeltReports.generate(quake(4.0), ankara.copy(districts = emptyList()), Random(1)).isEmpty())
    }
}
