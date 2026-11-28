package com.ilkimeren.sarsinti.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkerSizeTest {

    @Test
    fun `taban büyüklükte en küçük işaretçi`() {
        assertEquals(5f, MarkerSize.radiusDp(2.0), 0.001f)
    }

    @Test
    fun `her büyüklük birimi 3 dp büyütüyor`() {
        assertEquals(8f, MarkerSize.radiusDp(3.0), 0.001f)
        assertEquals(11f, MarkerSize.radiusDp(4.0), 0.001f)
        assertEquals(14f, MarkerSize.radiusDp(5.0), 0.001f)
    }

    @Test
    fun `sınırların dışı kırpılıyor`() {
        assertEquals(MarkerSize.MIN_RADIUS_DP, MarkerSize.radiusDp(1.2), 0.001f)
        assertEquals(MarkerSize.MAX_RADIUS_DP, MarkerSize.radiusDp(7.8), 0.001f)
        assertEquals(MarkerSize.MIN_RADIUS_DP, MarkerSize.radiusDp(Double.NaN), 0.001f)
    }

    @Test
    fun `büyüklük arttıkça yarıçap azalmıyor`() {
        val radii = (20..80).map { MarkerSize.radiusDp(it / 10.0) }
        assertTrue(radii.zipWithNext().all { (a, b) -> b >= a })
    }
}
