package com.ilkimeren.sarsinti.data.model

/**
 * Acil durum toplanma alanı (bağlam 3.10). Kaynak OpenStreetMap (`emergency=assembly_point`).
 *
 * @property osmKey "node/123" ya da "way/456" (OSM'de tür + kimlik benzersizdir).
 * @property name OSM'de ad yoksa `null`.
 */
data class AssemblyArea(
    val osmKey: String,
    val name: String?,
    val latitude: Double,
    val longitude: Double,
)

data class NearbyAssemblyArea(val area: AssemblyArea, val distanceKm: Double)
