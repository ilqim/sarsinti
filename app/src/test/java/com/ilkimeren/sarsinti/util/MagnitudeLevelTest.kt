package com.ilkimeren.sarsinti.util

import org.junit.Assert.assertEquals
import org.junit.Test

class MagnitudeLevelTest {

    @Test
    fun `3'ün altı MINOR`() {
        assertEquals(MagnitudeLevel.MINOR, MagnitudeLevel.from(0.0))
        assertEquals(MagnitudeLevel.MINOR, MagnitudeLevel.from(2.99))
    }

    @Test
    fun `sınır değerler üst seviyeye dahil`() {
        assertEquals(MagnitudeLevel.LIGHT, MagnitudeLevel.from(3.0))
        assertEquals(MagnitudeLevel.MODERATE, MagnitudeLevel.from(4.0))
        assertEquals(MagnitudeLevel.STRONG, MagnitudeLevel.from(5.0))
    }

    @Test
    fun `aralık içi değerler`() {
        assertEquals(MagnitudeLevel.LIGHT, MagnitudeLevel.from(3.9))
        assertEquals(MagnitudeLevel.MODERATE, MagnitudeLevel.from(4.6))
        assertEquals(MagnitudeLevel.STRONG, MagnitudeLevel.from(7.8))
    }

    @Test
    fun `geçersiz değer MINOR`() {
        assertEquals(MagnitudeLevel.MINOR, MagnitudeLevel.from(Double.NaN))
    }
}
