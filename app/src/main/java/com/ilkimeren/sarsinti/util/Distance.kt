package com.ilkimeren.sarsinti.util

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * İki nokta arasındaki yüzey mesafesi (Haversine). Saf Kotlin, birim testli.
 *
 * Dünya küre kabul edilir (ortalama yarıçap 6371 km); deprem ölçeğindeki mesafelerde hata %0,5'in
 * altındadır. Android'in `Location.distanceBetween` fonksiyonu yerine bu kullanılır ki testler
 * cihaz olmadan çalışsın.
 */
object Distance {

    const val EARTH_RADIUS_KM: Double = 6371.0

    /** Bir enlem derecesinin yaklaşık uzunluğu (km). */
    private const val KM_PER_DEGREE: Double = 111.195

    fun km(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        // Kayan nokta hatasıyla 1'i aşarsa asin NaN vermesin.
        return 2 * EARTH_RADIUS_KM * asin(sqrt(min(1.0, a)))
    }

    /**
     * Merkezden [radiusKm] yarıçaplı daireyi içine alan enlem/boylam dikdörtgeni. Room sorgusunda
     * adayları daraltmak için kullanılır; kesin süzme [km] ile yapılır.
     *
     * Türkiye ve çevresi için yazıldı: kutuplara ve 180. boylama yakın noktalar ele alınmaz.
     */
    fun boundsAround(latitude: Double, longitude: Double, radiusKm: Double): GeoBounds {
        val latDelta = radiusKm / KM_PER_DEGREE
        // Boylam dereceleri enlem arttıkça kısalır; kutuya en geniş enlemi alacak kadar pay eklenir.
        val widestLatitude = min(89.0, abs(latitude) + latDelta)
        val lonDelta = radiusKm / (KM_PER_DEGREE * cos(Math.toRadians(widestLatitude)))
        return GeoBounds(
            minLatitude = latitude - latDelta,
            maxLatitude = latitude + latDelta,
            minLongitude = longitude - lonDelta,
            maxLongitude = longitude + lonDelta,
        )
    }
}

data class GeoBounds(
    val minLatitude: Double,
    val maxLatitude: Double,
    val minLongitude: Double,
    val maxLongitude: Double,
) {
    fun contains(latitude: Double, longitude: Double): Boolean =
        latitude in minLatitude..maxLatitude && longitude in minLongitude..maxLongitude
}
