package com.ilkimeren.sarsinti.data.model

/** Detay sayfasındaki "aynı bölgedeki diğer depremler" listesinin bir satırı. */
data class NearbyEarthquake(
    val earthquake: Earthquake,
    /** Detayı açık olan depremin merkez üssüne uzaklık. */
    val distanceKm: Double,
)
