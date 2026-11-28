package com.ilkimeren.sarsinti.util

/**
 * Harita işaretçisinin büyüklüğe göre yarıçapı (dp). Saf Kotlin, birim testli.
 *
 * M2 → 5 dp, her büyüklük birimi +3 dp: M3 → 8, M4 → 11, M5 → 14, M6 → 17; 20 dp'de durur.
 * Doğrusal artış, büyük depremleri öne çıkarırken küçükleri haritada nokta kadar bırakır.
 */
object MarkerSize {

    const val MIN_RADIUS_DP: Float = 5f
    const val MAX_RADIUS_DP: Float = 20f
    private const val BASE_MAGNITUDE = 2.0
    private const val DP_PER_MAGNITUDE = 3f

    fun radiusDp(magnitude: Double): Float {
        if (magnitude.isNaN()) return MIN_RADIUS_DP
        val radius = MIN_RADIUS_DP + ((magnitude - BASE_MAGNITUDE) * DP_PER_MAGNITUDE).toFloat()
        return radius.coerceIn(MIN_RADIUS_DP, MAX_RADIUS_DP)
    }
}
