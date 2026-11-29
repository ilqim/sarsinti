package com.ilkimeren.sarsinti.data.repository

import com.ilkimeren.sarsinti.data.model.CircleResponse
import com.ilkimeren.sarsinti.data.model.CircleStatus
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.util.FeltEligibilityChecker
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
    /** Çember kaydına konum eklenebildi mi? */
    val locationShared: Boolean = false,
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
) {

    /**
     * @param withLocation Uygulama öndeyken `true`: izin varsa o anki konum çember kaydına eklenir.
     *   Arka planda (bildirimdeki [Hissetmedim]) konum alınmaz.
     */
    suspend fun respond(eventId: String, response: QuakeResponse, withLocation: Boolean): QuakeResponseResult {
        val felt = when (response) {
            is QuakeResponse.FeltSafe -> feltReportRepository.submit(eventId, felt = true, intensity = response.intensity)
            QuakeResponse.NotFelt -> feltReportRepository.submit(eventId, felt = false, intensity = null)
            QuakeResponse.Help, QuakeResponse.Resolved -> null
        }
        val earthquake: Earthquake? = earthquakeRepository.observeEarthquake(eventId).first()
        val location = if (withLocation && locationRepository.hasLocationPermission()) {
            locationRepository.currentCoordinates()
        } else {
            null
        }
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
                location = location,
            ),
        )
        return QuakeResponseResult(felt, circle, locationShared = location != null)
    }
}
