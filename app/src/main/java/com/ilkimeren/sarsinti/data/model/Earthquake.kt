package com.ilkimeren.sarsinti.data.model

/**
 * Uygulamanın kullandığı deprem modeli. Ekranlar Room/Retrofit sınıflarını değil bunu görür.
 *
 * @property timeMillis Deprem zamanı, epoch milisaniye (UTC). Ekranda Türkiye saatiyle gösterilir.
 */
data class Earthquake(
    val eventId: String,
    val timeMillis: Long,
    val latitude: Double,
    val longitude: Double,
    val depthKm: Double,
    val magnitude: Double,
    val magnitudeType: String,
    val location: String,
    val province: String?,
    val district: String?,
)
