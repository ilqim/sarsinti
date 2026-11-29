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
import com.ilkimeren.sarsinti.data.repository.QuakeResponse
import com.ilkimeren.sarsinti.ui.sarsintiApplication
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

data class HelpUiState(
    val phase: HelpPhase = HelpPhase.SENDING,
    /** Konum paylaşıldı mı; `null`: bilinmiyor (ekran göndermeden açıldı), satır gösterilmez. */
    val locationShared: Boolean? = null,
    val isResolving: Boolean = false,
    val showResolveConfirm: Boolean = false,
    /** "Artık güvendeyim" gönderildi: ekran kapanır. */
    val resolved: Boolean = false,
)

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
            _uiState.update { it.copy(phase = HelpPhase.SENT) }
        }
    }

    private fun send() {
        viewModelScope.launch {
            val result = responder.respond(eventId, QuakeResponse.Help, withLocation = true)
            _uiState.update {
                it.copy(
                    phase = when (result.circle) {
                        CircleResult.OK -> HelpPhase.SENT
                        CircleResult.QUEUED -> HelpPhase.QUEUED
                        CircleResult.NOT_IN_CIRCLE -> HelpPhase.NOT_IN_CIRCLE
                        else -> HelpPhase.FAILED
                    },
                    locationShared = result.locationShared,
                )
            }
        }
    }

    fun retry() {
        _uiState.update { it.copy(phase = HelpPhase.SENDING) }
        send()
    }

    fun askResolve() = _uiState.update { it.copy(showResolveConfirm = true) }

    fun cancelResolve() = _uiState.update { it.copy(showResolveConfirm = false) }

    fun resolve() {
        _uiState.update { it.copy(showResolveConfirm = false, isResolving = true) }
        viewModelScope.launch {
            responder.respond(eventId, QuakeResponse.Resolved, withLocation = true)
            _uiState.update { it.copy(isResolving = false, resolved = true) }
        }
    }

    companion object {
        private const val EVENT_ID_KEY = "eventId"
        private const val SEND_KEY = "send"
        private const val SENT_KEY = "helpSent"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val savedState = createSavedStateHandle()
                HelpViewModel(
                    eventId = checkNotNull(savedState.get<String>(EVENT_ID_KEY)) { "Yardım rotasında eventId yok" },
                    send = savedState.get<Boolean>(SEND_KEY) ?: true,
                    responder = sarsintiApplication().container.earthquakeResponder,
                    savedState = savedState,
                )
            }
        }
    }
}
