package com.ilkimeren.sarsinti.util

/**
 * Deprem büyüklüğünün renk kodu için sınıflandırması.
 *
 * Sınırlar (bağlam dosyası 3.3): <3 yeşil, 3–4 sarı, 4–5 turuncu, ≥5 kırmızı.
 * Alt sınır dahil, üst sınır hariçtir: 4.0 → [MODERATE].
 */
enum class MagnitudeLevel {
    MINOR,
    LIGHT,
    MODERATE,
    STRONG;

    companion object {
        fun from(magnitude: Double): MagnitudeLevel = when {
            magnitude.isNaN() -> MINOR
            magnitude < 3.0 -> MINOR
            magnitude < 4.0 -> LIGHT
            magnitude < 5.0 -> MODERATE
            else -> STRONG
        }
    }
}
