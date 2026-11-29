package com.ilkimeren.sarsinti.data.remote

import com.ilkimeren.sarsinti.data.model.AssemblyArea
import com.ilkimeren.sarsinti.util.AssemblyAreaPolicy
import kotlinx.serialization.Serializable
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST

/**
 * OpenStreetMap Overpass API (bağlam 2.2): ücretsiz, anahtar yok. Sorgu `data` alanında gönderilir
 * (`util/AssemblyAreaPolicy.query`). Ana sunucu yoğunlukta tarayıcıya benzemeyen istemcilere 406,
 * sık istek atanlara 429 döndürüyor (15b); istemci açıklayıcı başlıklar gönderir ve yanıt alamazsa
 * bir kez yedek sunucuyu dener.
 */
interface OverpassApi {

    @FormUrlEncoded
    @POST("api/interpreter")
    suspend fun query(@Field("data") data: String): OverpassResponse

    companion object {
        const val BASE_URL = "https://overpass-api.de/"

        /** Herkese açık ikinci Overpass sunucusu (overpass.private.coffee). */
        const val FALLBACK_BASE_URL = "https://overpass.private.coffee/"
    }
}

@Serializable
data class OverpassResponse(val elements: List<OverpassElement> = emptyList())

/** Nokta (node) için `lat`/`lon`; alan (way/relation) için `out center` ile `center`. */
@Serializable
data class OverpassElement(
    val type: String,
    val id: Long,
    val lat: Double? = null,
    val lon: Double? = null,
    val center: OverpassCenter? = null,
    val tags: Map<String, String> = emptyMap(),
)

@Serializable
data class OverpassCenter(val lat: Double, val lon: Double)

/** Konumu olmayan öğe atlanır. */
fun OverpassElement.toAssemblyArea(): AssemblyArea? {
    val latitude = lat ?: center?.lat ?: return null
    val longitude = lon ?: center?.lon ?: return null
    return AssemblyArea(
        osmKey = "$type/$id",
        name = AssemblyAreaPolicy.displayName(tags),
        latitude = latitude,
        longitude = longitude,
    )
}
