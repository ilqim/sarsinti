package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.FeltReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeltSummaryCalculatorTest {

    private var next = 0
    private fun report(felt: Boolean, intensity: Int?, district: String?, demo: Boolean = false) =
        FeltReport("u${next++}", felt, intensity, "Ankara", district, demo)

    @Test
    fun `boş liste`() {
        val summary = FeltSummaryCalculator.summarize(emptyList())
        assertEquals(0, summary.total)
        assertEquals(0, summary.notFeltPercent)
        assertTrue(summary.districts.isEmpty())
        assertTrue(summary.mostFelt.isEmpty())
        assertFalse(summary.includesDemo)
    }

    @Test
    fun `ilçe ortalaması ve sıralama`() {
        val summary = FeltSummaryCalculator.summarize(
            listOf(
                report(true, 4, "Çankaya"),
                report(true, 2, "Çankaya"),
                report(true, 5, "Sincan"),
                report(true, 4, "Sincan"),
                report(true, 1, "Polatlı"),
                report(false, null, "Polatlı"),
            ),
        )
        assertEquals(6, summary.total)
        assertEquals(5, summary.feltCount)
        assertEquals(1, summary.notFeltCount)
        assertEquals(17, summary.notFeltPercent)
        assertEquals(listOf("Sincan", "Çankaya", "Polatlı"), summary.districts.map { it.district })
        assertEquals(4.5, summary.districts[0].averageIntensity, 1e-9)
        assertEquals(3.0, summary.districts[1].averageIntensity, 1e-9)
        assertEquals(2, summary.districts[0].count)
    }

    @Test
    fun `en çok hissedilenler en az iki yanıtlı ilçelerden seçilir`() {
        val summary = FeltSummaryCalculator.summarize(
            listOf(
                report(true, 5, "Polatlı"),
                report(true, 3, "Çankaya"),
                report(true, 3, "Çankaya"),
                report(true, 2, "Sincan"),
                report(true, 2, "Sincan"),
                report(true, 1, "Etimesgut"),
                report(true, 1, "Etimesgut"),
            ),
        )
        assertEquals(listOf("Çankaya", "Sincan"), summary.mostFelt.map { it.district })
    }

    @Test
    fun `iki yanıtlı ilçe yoksa tümünden seçilir`() {
        val summary = FeltSummaryCalculator.summarize(listOf(report(true, 2, "Sincan"), report(true, 4, "Çankaya")))
        assertEquals(listOf("Çankaya", "Sincan"), summary.mostFelt.map { it.district })
    }

    @Test
    fun `ilçesiz kayıt sayılır ama ilçe listesine girmez`() {
        val summary = FeltSummaryCalculator.summarize(listOf(report(true, 3, null), report(false, null, null, demo = true)))
        assertEquals(2, summary.total)
        assertEquals(1, summary.feltCount)
        assertTrue(summary.districts.isEmpty())
        assertTrue(summary.includesDemo)
    }

    @Test
    fun `eşit ortalamada çok yanıtlı önce, sonra Türkçe alfabe`() {
        val summary = FeltSummaryCalculator.summarize(
            listOf(report(true, 3, "Ömerli"), report(true, 3, "Çatalca"), report(true, 3, "Zeytinburnu"), report(true, 3, "Zeytinburnu")),
        )
        assertEquals(listOf("Zeytinburnu", "Çatalca", "Ömerli"), summary.districts.map { it.district })
    }
}
