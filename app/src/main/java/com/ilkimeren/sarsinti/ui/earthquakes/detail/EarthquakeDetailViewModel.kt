package com.ilkimeren.sarsinti.ui.earthquakes.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.BuildConfig
import com.ilkimeren.sarsinti.data.model.CircleStatus
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.repository.CircleRepository
import com.ilkimeren.sarsinti.data.repository.CircleResult
import com.ilkimeren.sarsinti.data.repository.CircleState
import com.ilkimeren.sarsinti.data.repository.EarthquakeRepository
import com.ilkimeren.sarsinti.data.repository.EarthquakeResponder
import com.ilkimeren.sarsinti.data.repository.FeltReportRepository
import com.ilkimeren.sarsinti.data.repository.FeltReportsState
import com.ilkimeren.sarsinti.data.repository.FeltSubmitResult
import com.ilkimeren.sarsinti.data.repository.QuakeResponse
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import com.ilkimeren.sarsinti.util.Distance
import com.ilkimeren.sarsinti.util.FeltEligibilityChecker
import com.ilkimeren.sarsinti.util.FeltSummaryCalculator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Tek bir depremin detayı. Veri yalnızca önbellekten okunur; liste yenilendikçe (ör. AFAD
 * büyüklüğü revize ettiğinde) detay da kendiliğinden güncellenir.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EarthquakeDetailViewModel(
    private val eventId: String,
    repository: EarthquakeRepository,
    settingsRepository: SettingsRepository,
    private val feltReportRepository: FeltReportRepository,
    circleRepository: CircleRepository,
    private val responder: EarthquakeResponder,
    /** Bildirimdeki [Güvendeyim] ile açıldıysa puan paneli hemen açılır (11, 12c). */
    openFelt: Boolean = false,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    /** Hissedilme bölümünün ekrana özgü durumu (gönderiliyor, mesaj, panel). */
    private data class FeltLocal(
        val isSubmitting: Boolean = false,
        val message: FeltMessage? = null,
        val showRatingSheet: Boolean = false,
    )

    private val feltLocal = MutableStateFlow(FeltLocal(showRatingSheet = openFelt))

    private val minuteTicker = flow {
        while (true) {
            emit(clock())
            delay(TICK_INTERVAL_MILLIS)
        }
    }

    private val content = repository.observeEarthquake(eventId)
        .distinctUntilChanged()
        .flatMapLatest { earthquake ->
            if (earthquake == null) {
                flowOf(EarthquakeDetailUiState(isLoading = false))
            } else {
                repository.observeNearby(earthquake, NEARBY_RADIUS_KM, NEARBY_WINDOW_MILLIS).map { nearby ->
                    EarthquakeDetailUiState(isLoading = false, earthquake = earthquake, nearby = nearby)
                }
            }
        }

    private val settings = settingsRepository.settings

    /** Yanıtlarım + Aile Çemberi'ndeki bu depreme ait durumum (12c). */
    private val feltReports = combine(feltReportRepository.observe(eventId), circleRepository.observe()) { reports, circle ->
        reports to (circle as? CircleState.InCircle)?.let { inCircle ->
            inCircle.responses.firstOrNull { it.uid == inCircle.myUid && it.eventId == eventId }?.status
        }
    }

    val uiState: StateFlow<EarthquakeDetailUiState> = combine(
        content,
        minuteTicker,
        settings,
        feltReports,
        feltLocal,
    ) { state, now, settings, (reports, myCircleStatus), local ->
        val earthquake = state.earthquake
        val home = settings.homeLocation
        state.copy(
            nowMillis = now,
            distanceFromHomeKm = if (home != null && earthquake != null) {
                Distance.km(home.latitude, home.longitude, earthquake.latitude, earthquake.longitude)
            } else {
                null
            },
            felt = FeltUiState(
                isLoading = reports is FeltReportsState.Loading,
                isError = reports is FeltReportsState.Error,
                summary = (reports as? FeltReportsState.Loaded)?.let { FeltSummaryCalculator.summarize(it.reports) },
                myReport = (reports as? FeltReportsState.Loaded)?.let { loaded ->
                    loaded.reports.firstOrNull { !it.isDemo && it.uid == loaded.myUid }
                },
                eligibility = earthquake?.let { FeltEligibilityChecker.check(it, settings, now) }
                    ?: FeltUiState().eligibility,
                // v1.0.1: release derlemesinde demo düğmeleri hiç görünmez (ayar da gizli).
                demoMode = settings.demoMode && BuildConfig.DEBUG,
                isSubmitting = local.isSubmitting,
                message = local.message,
                showRatingSheet = local.showRatingSheet,
                myCircleStatus = myCircleStatus,
            ),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = EarthquakeDetailUiState(nowMillis = clock()),
    )

    fun openRatingSheet() = feltLocal.update { it.copy(showRatingSheet = true, message = null) }

    fun dismissRatingSheet() = feltLocal.update { it.copy(showRatingSheet = false) }

    /** "Hissettim, güvendeyim" (1–5 puanla). */
    fun submitFelt(intensity: Int) = respond(QuakeResponse.FeltSafe(intensity))

    fun submitNotFelt() = respond(QuakeResponse.NotFelt)

    /** "Artık güvendeyim" (12d): açık yardım isteğini kapatır. ("Yardım lazım" Yardım ekranını açar.) */
    fun resolveHelp() = respond(QuakeResponse.Resolved)

    private fun respond(response: QuakeResponse) {
        if (feltLocal.value.isSubmitting) return
        feltLocal.update { it.copy(isSubmitting = true, message = null, showRatingSheet = false) }
        viewModelScope.launch {
            val result = responder.respond(eventId, response, withLocation = true)
            val message = when (result.felt) {
                FeltSubmitResult.SENT -> if (result.circle == CircleResult.OK) FeltMessage.SENT_WITH_CIRCLE else FeltMessage.SENT
                FeltSubmitResult.QUEUED -> FeltMessage.QUEUED
                FeltSubmitResult.NO_HOME -> FeltMessage.NO_HOME
                FeltSubmitResult.FAILED -> FeltMessage.FAILED
                // "Artık güvendeyim" hissedilme kaydı yazmaz; sonuç çemberden.
                null -> if (result.circle == CircleResult.OK || result.circle == CircleResult.QUEUED) null else FeltMessage.FAILED
            }
            feltLocal.update { it.copy(isSubmitting = false, message = message) }
        }
    }

    fun generateDemo() {
        val earthquake: Earthquake = uiState.value.earthquake ?: return
        viewModelScope.launch {
            val ok = feltReportRepository.generateDemo(earthquake)
            feltLocal.update { it.copy(message = if (ok) null else FeltMessage.DEMO_FAILED) }
        }
    }

    fun clearDemo() {
        feltReportRepository.clearDemo(eventId)
        feltLocal.update { it.copy(message = null) }
    }

    companion object {
        private const val TICK_INTERVAL_MILLIS = 60_000L
        private const val EVENT_ID_KEY = "eventId"
        private const val OPEN_FELT_KEY = "openFelt"

        /** "Aynı bölgedeki diğer depremler": merkez üssüne bu kadar km içindekiler (plan 03). */
        const val NEARBY_RADIUS_KM: Double = 50.0

        /** … ve deprem zamanından bu kadar gün önce/sonra olanlar. */
        const val NEARBY_WINDOW_DAYS: Int = 7
        private const val NEARBY_WINDOW_MILLIS: Long = NEARBY_WINDOW_DAYS * 24L * 60 * 60 * 1000

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                // `EarthquakeDetailRoute.eventId`: tür güvenli rota parametreleri
                // SavedStateHandle'a alan adıyla yazılır.
                val savedState = createSavedStateHandle()
                val eventId = checkNotNull(savedState.get<String>(EVENT_ID_KEY)) {
                    "Detay rotasında eventId yok"
                }
                val container = sarsintiApplication().container
                EarthquakeDetailViewModel(
                    eventId = eventId,
                    repository = container.earthquakeRepository,
                    settingsRepository = container.settingsRepository,
                    feltReportRepository = container.feltReportRepository,
                    circleRepository = container.circleRepository,
                    responder = container.earthquakeResponder,
                    // Yalnızca EarthquakeDetailRoute taşır (bildirimden açılış).
                    openFelt = savedState.get<Boolean>(OPEN_FELT_KEY) ?: false,
                )
            }
        }
    }
}
