package com.ilkimeren.sarsinti.data.repository

import com.ilkimeren.sarsinti.data.model.CircleResponse
import com.ilkimeren.sarsinti.data.model.CircleStatus
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.LocalHelpRequest
import com.ilkimeren.sarsinti.util.FeltEligibilityChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first

/** Bir depreme verilen yanıt (12c): bildirimdeki ve ekranlardaki üç seçenek. */
sealed interface QuakeResponse {
    /** Hissettim, güvendeyim (1–5 puanla). */
    data class FeltSafe(val intensity: Int) : QuakeResponse

    /** Hissettim, yardım lazım. */
    data object Help : QuakeResponse

    data object NotFelt : QuakeResponse

    /** Yardım istemiştim, artık güvendeyim (12d): açık yardım isteğini kapatır. */
    data object Resolved : QuakeResponse
}

/**
 * @property felt Hissedilme kaydının sonucu ([QuakeResponse.Help] hissedilme kaydı yazmaz: puan sorulmaz).
 * @property circle Çember yazımının sonucu; çemberde değilse [CircleResult.NOT_IN_CIRCLE].
 */
data class QuakeResponseResult(
    val felt: FeltSubmitResult?,
    val circle: CircleResult,
    /**
     * 18: Konum yanıttan sonra arka planda eklenir; bitince konumun çember kaydına eklenip
     * eklenmediğini verir. `null`: konum istenmedi (izin yok, arka plan ya da çemberde değil).
     */
    val location: Deferred<Boolean>? = null,
)

/**
 * Deprem yanıtını iki yere yazar (12c): hissedilme kaydı (herkese açık, ilçe özeti) ve kullanıcı
 * çemberdeyse Aile Çemberi durumu (yalnızca üyeler). Bildirim, detay sayfası ve çember ekranı
 * aynı yolu kullanır.
 */
class EarthquakeResponder(
    private val earthquakeRepository: EarthquakeRepository,
    private val feltReportRepository: FeltReportRepository,
    private val circleRepository: CircleRepository,
    private val locationRepository: LocationRepository,
    private val settingsRepository: SettingsRepository,
    /** Konum ekleme ekrandan çıkılsa da sürsün diye uygulama kapsamında çalışır. */
    private val scope: CoroutineScope,
) {

    /**
     * @param withLocation Uygulama öndeyken `true`: izin varsa o anki konum çember kaydına eklenir.
     *   Arka planda (bildirimdeki [Hissetmedim]) konum alınmaz.
     *
     * 18: Yanıt önce konumsuz ve hemen yazılır; konum (GPS bina içinde 15 sn'yi bulabilir) gelince
     * ayrıca eklenir. Önceden yanıt konumu bekliyordu: "Yardım lazım" ve "Artık güvendeyim"
     * diğer üyelere 30 sn'ye varan gecikmeyle ulaşıyordu.
     */
    suspend fun respond(eventId: String, response: QuakeResponse, withLocation: Boolean): QuakeResponseResult {
        val felt = when (response) {
            is QuakeResponse.FeltSafe -> feltReportRepository.submit(eventId, felt = true, intensity = response.intensity)
            QuakeResponse.NotFelt -> feltReportRepository.submit(eventId, felt = false, intensity = null)
            QuakeResponse.Help, QuakeResponse.Resolved -> null
        }
        val earthquake: Earthquake? = earthquakeRepository.observeEarthquake(eventId).first()
        val circle = circleRepository.setResponse(
            CircleResponse(
                eventId = eventId,
                eventLabel = earthquake?.let { FeltEligibilityChecker.label(it) },
                // Deprem önbellekte yoksa (beklenmez) şimdiki zaman: yanıt yine 24 saat görünür.
                eventTimeMillis = earthquake?.timeMillis ?: System.currentTimeMillis(),
                status = when (response) {
                    is QuakeResponse.FeltSafe -> CircleStatus.SAFE
                    QuakeResponse.Help -> CircleStatus.HELP
                    QuakeResponse.NotFelt -> CircleStatus.NOT_FELT
                    QuakeResponse.Resolved -> CircleStatus.RESOLVED
                },
                intensity = (response as? QuakeResponse.FeltSafe)?.intensity,
                location = null,
            ),
        )
        // 18: çemberde değilken yardım isteği cihazda tutulur (Ana Sayfa'da 112'li kart);
        // "Artık güvendeyim" (çemberde olsun olmasın) kapatır.
        when (response) {
            QuakeResponse.Help -> if (circle == CircleResult.NOT_IN_CIRCLE) {
                settingsRepository.setLocalHelpRequest(
                    LocalHelpRequest(eventId, earthquake?.let { FeltEligibilityChecker.label(it) }, System.currentTimeMillis()),
                )
            }
            QuakeResponse.Resolved -> {
                val local = settingsRepository.settings.first().localHelpRequest
                if (local?.eventId == eventId) settingsRepository.setLocalHelpRequest(null)
            }
            else -> Unit
        }
        val delivered = circle == CircleResult.OK || circle == CircleResult.QUEUED
        // "Artık güvendeyim"de konum eklenmez: kapanan isteğin konumu artık gerekmez.
        val wantsLocation = withLocation && response != QuakeResponse.Resolved
        val canLocate = locationRepository.hasLocationPermission() && locationRepository.isLocationEnabled()
        val location = if (wantsLocation && delivered && canLocate) shareLocation(eventId) else null
        return QuakeResponseResult(felt, circle, location)
    }

    /**
     * 18: O anki konumu alıp yanıta ekler (yanıtın durumu değişmez). Yardım ekranı, izin ya da konum
     * servisi sonradan açılınca da çağırır. Ekrandan çıkılsa da sürer.
     */
    /** 18: bu depreme cihazda tutulan (çembersiz) açık yardım isteği var mı? */
    suspend fun hasLocalHelp(eventId: String): Boolean =
        settingsRepository.settings.first().localHelpRequest?.eventId == eventId

    fun shareLocation(eventId: String): Deferred<Boolean> = scope.async {
        val coordinates = runCatching { locationRepository.currentCoordinates() }.getOrNull()
            ?: return@async false
        val result = circleRepository.setResponseLocation(eventId, coordinates)
        result == CircleResult.OK || result == CircleResult.QUEUED
    }
}
