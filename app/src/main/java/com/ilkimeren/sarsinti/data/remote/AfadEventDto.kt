package com.ilkimeren.sarsinti.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * AFAD yanıtındaki tek bir deprem kaydı.
 *
 * AFAD sayısal alanları da **metin** olarak gönderiyor (`"magnitude":"1.5"`), bu yüzden alanlar
 * `String`; sayıya dönüşüm [toEntityOrNull] içinde yapılır. Zorunlu olmayan alanlar boş gelebilir.
 */
@Serializable
data class AfadEventDto(
    @SerialName("eventID") val eventId: String,
    val date: String,
    val latitude: String,
    val longitude: String,
    val depth: String,
    val magnitude: String,
    val type: String? = null,
    val location: String? = null,
    val country: String? = null,
    val province: String? = null,
    val district: String? = null,
    val neighborhood: String? = null,
    val rms: String? = null,
    val isEventUpdate: Boolean? = null,
    val lastUpdateDate: String? = null,
)

/** AFAD yanıtları için JSON ayarları; Retrofit ve birim testler aynı nesneyi kullanır. */
val AfadJson: Json = Json {
    // AFAD yeni alan eklerse ayrıştırma bozulmasın.
    ignoreUnknownKeys = true
    // Sayılar bir gün tırnaksız gelirse de String alanlara okunabilsin.
    isLenient = true
    // Zorunlu olmayan alanlar için `null` → varsayılan değer.
    coerceInputValues = true
}
