package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.Province

/**
 * Konum adlarını il/ilçe listesiyle eşleştirir. Saf Kotlin, birim testli.
 *
 * Android `Geocoder` il/ilçe adlarını cihaz diline ve üreticiye göre farklı yazabilir
 * ("Ankara", "Ankara Province", "ankara ili"); karşılaştırma Türkçe karakter ve büyük/küçük harf
 * duyarsızdır ve bu ekler atılır. Eşleşmezse en yakın il merkezi kullanılır.
 */
object PlaceMatcher {

    private val suffixes = listOf(" province", " ili", " il", " district", " ilcesi", " merkez")

    fun matchProvince(provinces: List<Province>, rawName: String?): Province? {
        val key = clean(rawName) ?: return null
        return provinces.firstOrNull { ProvinceSearch.normalize(it.name) == key }
    }

    fun matchDistrict(province: Province, rawName: String?): String? {
        val key = clean(rawName) ?: return null
        return province.districts.firstOrNull { ProvinceSearch.normalize(it) == key }
    }

    /** Koordinata en yakın il merkezi. */
    fun nearestProvince(provinces: List<Province>, latitude: Double, longitude: Double): Province? =
        provinces.minByOrNull { Distance.km(latitude, longitude, it.latitude, it.longitude) }

    private fun clean(rawName: String?): String? {
        var key = rawName?.let { ProvinceSearch.normalize(it) }?.takeIf { it.isNotEmpty() } ?: return null
        suffixes.forEach { suffix -> if (key.endsWith(suffix)) key = key.removeSuffix(suffix).trim() }
        return key.takeIf { it.isNotEmpty() }
    }
}
