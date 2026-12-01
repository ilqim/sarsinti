package com.ilkimeren.sarsinti.ui.help

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.data.repository.CircleResult
import com.ilkimeren.sarsinti.data.repository.EarthquakeResponder
import com.ilkimeren.sarsinti.data.repository.LocationRepository
import com.ilkimeren.sarsinti.data.repository.QuakeResponse
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Yardım isteğinin durumu (12d). */
enum class HelpPhase {
    SENDING,

    /** Çembere iletildi. */
    SENT,

    /** İnternet yok; Firestore kaydı cihazda bekletir, bağlantı gelince iletir. */
    QUEUED,

    /** Aile Çemberi yok: yalnızca 112. */
    NOT_IN_CIRCLE,
    FAILED,
}

/** 18: Konum neden paylaşılamadı; ekran buna göre izni ya da konum servisini açtırır. */
enum class LocationProblem {
    NO_PERMISSION,
    SERVICE_OFF,

    /** İzin ve servis açık ama konum bulunamadı (ör. kapalı alan); "Tekrar dene". */
    UNAVAILABLE,
}

data class HelpUiState(
    val phase: HelpPhase = HelpPhase.SENDING,
    /** Konum paylaşıldı mı; `null`: bilinmiyor (ekran göndermeden açıldı) ya da istenmedi, satır gösterilmez. */
    val locationShared: Boolean? = null,
    /** 18: konum arka planda ekleniyor ("Konumunuz ekleniyor…"). */
    val isLocating: Boolean = false,
    /** 18: konum paylaşılamadıysa nedeni; `null`: sorun yok ya da bilinmiyor. */
    val locationProblem: LocationProblem? = null,
    /**
     * 18: izin / "Konum açılsın mı?" penceresi bir kez kendiliğinden açılır (yardım isteyen
     * düğme aramak zorunda kalmasın); reddedilirse düğmeyle tekrar istenir.
     */
    val autoPromptPending: Boolean = false,
    /**
     * 18: "Gönderiliyor…" kısa bir beklemeden sonra gösterilir. Çemberde olmayan kişi bir an
     * "gönderiliyor" görüp sonra yalnızca 112 görmesin (çember yoksa sonuç hemen gelir).
     */
    val sendingVisible: Boolean = false,
    val isResolving: Boolean = false,
    val showResolveConfirm: Boolean = false,
    /** "Artık güvendeyim" gönderildi: ekran kapanır. */
    val resolved: Boolean = false,
) {
    /** Durum kartı ve "Artık güvendeyim" yalnızca çemberdeyken (ya da gönderim sürüp görünür olunca). */
    val showsCircleStatus: Boolean
        get() = phase != HelpPhase.NOT_IN_CIRCLE && (phase != HelpPhase.SENDING || sendingVisible)

    /** 18: çembersiz istek de cihazda açık kalır; "Artık güvendeyim" onu da kapatır. */
    val showsResolve: Boolean get() = phase == HelpPhase.NOT_IN_CIRCLE || showsCircleStatus
}

/**
 * Yardım ekranı (12d, kullanıcı kararı): yeni "Yardım lazım" basışında ([send]) yardım isteği bir
 * kez gönderilir (çemberdeyse çembere, konumla); çemberde değilse yalnızca 112. Açık isteğin
 * "Yardım ekranı" düğmesiyle açılınca istek tekrar gönderilmez, "iletildi" gösterilir (12.5).
 * "Artık güvendeyim" isteği kapatır.
 */
class HelpViewModel(
    private val eventId: String,
    send: Boolean,
    private val responder: EarthquakeResponder,
    private val locationRepository: LocationRepository,
    savedState: SavedStateHandle,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HelpUiState())
    val uiState: StateFlow<HelpUiState> = _uiState.asStateFlow()

    init {
        // Ekran döndürülünce ya da süreç yeniden oluşunca istek tekrar gönderilmesin.
        if (send && savedState.get<Boolean>(SENT_KEY) != true) {
            savedState[SENT_KEY] = true
            send()
        } else {
            // Göndermeden açıldı (Ana Sayfa kartı, pano, detay): çembersiz istekse "iletildi" yazılmaz (18).
            viewModelScope.launch {
                val local = responder.hasLocalHelp(eventId)
                _uiState.update { it.copy(phase = if (local) HelpPhase.NOT_IN_CIRCLE else HelpPhase.SENT) }
            }
        }
    }

    private fun send() {
        viewModelScope.launch {
            delay(SENDING_VISIBLE_DELAY_MILLIS)
            _uiState.update { if (it.phase == HelpPhase.SENDING) it.copy(sendingVisible = true) else it }
        }
        viewModelScope.launch {
            val result = responder.respond(eventId, QuakeResponse.Help, withLocation = true)
            val location = result.location
            _uiState.update {
                it.copy(
                    phase = when (result.circle) {
                        CircleResult.OK -> HelpPhase.SENT
                        CircleResult.QUEUED -> HelpPhase.QUEUED
                        CircleResult.NOT_IN_CIRCLE -> HelpPhase.NOT_IN_CIRCLE
                        else -> HelpPhase.FAILED
                    },
                )
            }
            if (!result.circle.isDelivered()) return@launch
            if (location != null) {
                awaitLocation(location)
            } else {
                // İzin ya da konum servisi yok: ekran bir kez kendiliğinden açtırır.
                val problem = currentProblem()
                _uiState.update { it.copy(locationShared = false, locationProblem = problem, autoPromptPending = problem != null) }
            }
        }
    }

    private suspend fun awaitLocation(location: Deferred<Boolean>) {
        _uiState.update { it.copy(isLocating = true, locationShared = null, locationProblem = null) }
        val shared = location.await()
        _uiState.update {
            it.copy(
                isLocating = false,
                locationShared = shared,
                locationProblem = if (shared) null else currentProblem() ?: LocationProblem.UNAVAILABLE,
            )
        }
    }

    private fun currentProblem(): LocationProblem? = when {
        !locationRepository.hasLocationPermission() -> LocationProblem.NO_PERMISSION
        !locationRepository.isLocationEnabled() -> LocationProblem.SERVICE_OFF
        else -> null
    }

    /** Kendiliğinden açılan pencere gösterildi (sonucu ne olursa olsun bir daha kendiliğinden açılmaz). */
    fun onAutoPromptShown() = _uiState.update { it.copy(autoPromptPending = false) }

    /** 18: izin verildi ya da konum açıldı (ya da "Tekrar dene"): o anki konumu alıp ekler. */
    fun retryLocation() {
        if (_uiState.value.isLocating) return
        val problem = currentProblem()
        if (problem != null) {
            _uiState.update { it.copy(locationShared = false, locationProblem = problem) }
            return
        }
        // Hemen işaretlenir: izin sonucu ve ekrana dönüş (ON_RESUME) aynı anda çağırabilir.
        _uiState.update { it.copy(isLocating = true, locationShared = null, locationProblem = null) }
        viewModelScope.launch { awaitLocation(responder.shareLocation(eventId)) }
    }

    private fun CircleResult.isDelivered() = this == CircleResult.OK || this == CircleResult.QUEUED

    fun retry() {
        _uiState.update { it.copy(phase = HelpPhase.SENDING) }
        send()
    }

    fun askResolve() = _uiState.update { it.copy(showResolveConfirm = true) }

    fun cancelResolve() = _uiState.update { it.copy(showResolveConfirm = false) }

    fun resolve() {
        _uiState.update { it.copy(showResolveConfirm = false, isResolving = true) }
        viewModelScope.launch {
            // 18: konum beklenmez; "Artık güvendeyim" hemen iletilir.
            responder.respond(eventId, QuakeResponse.Resolved, withLocation = false)
            _uiState.update { it.copy(isResolving = false, resolved = true) }
        }
    }

    companion object {
        private const val EVENT_ID_KEY = "eventId"
        private const val SEND_KEY = "send"
        private const val SENT_KEY = "helpSent"
        private const val SENDING_VISIBLE_DELAY_MILLIS = 700L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val savedState = createSavedStateHandle()
                HelpViewModel(
                    eventId = checkNotNull(savedState.get<String>(EVENT_ID_KEY)) { "Yardım rotasında eventId yok" },
                    send = savedState.get<Boolean>(SEND_KEY) ?: true,
                    responder = sarsintiApplication().container.earthquakeResponder,
                    locationRepository = sarsintiApplication().container.locationRepository,
                    savedState = savedState,
                )
            }
        }
    }
}
