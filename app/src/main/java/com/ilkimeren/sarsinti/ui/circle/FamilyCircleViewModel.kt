package com.ilkimeren.sarsinti.ui.circle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.data.model.Circle
import com.ilkimeren.sarsinti.data.model.EarthquakeQuery
import com.ilkimeren.sarsinti.data.model.FeltEligibility
import com.ilkimeren.sarsinti.data.model.RespondableQuake
import com.ilkimeren.sarsinti.data.repository.CircleRepository
import com.ilkimeren.sarsinti.data.repository.CircleResult
import com.ilkimeren.sarsinti.data.repository.CircleState
import com.ilkimeren.sarsinti.data.repository.EarthquakeRepository
import com.ilkimeren.sarsinti.data.repository.EarthquakeResponder
import com.ilkimeren.sarsinti.data.repository.EarthquakeSyncPolicy
import com.ilkimeren.sarsinti.data.repository.FeltSubmitResult
import com.ilkimeren.sarsinti.data.repository.QuakeResponse
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import com.ilkimeren.sarsinti.util.CircleBoardBuilder
import com.ilkimeren.sarsinti.util.DisplayName
import com.ilkimeren.sarsinti.util.FeltEligibilityChecker
import com.ilkimeren.sarsinti.util.InviteCode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Aile Çemberi: kurma, katılma, son depreme yanıt, ayrılma, üye çıkarma (12, 12c). Serbest durum
 * düğmesi yoktur; yanıt yalnızca yanıt verilebilecek bir deprem varken verilir.
 */
class FamilyCircleViewModel(
    private val circleRepository: CircleRepository,
    private val settingsRepository: SettingsRepository,
    earthquakeRepository: EarthquakeRepository,
    private val responder: EarthquakeResponder,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    /** Ekrana özgü durum (işlem sürüyor, mesaj, pencere). */
    private data class Local(
        val isBusy: Boolean = false,
        val message: CircleMessage? = null,
        val dialog: CircleDialog? = null,
        val dialogError: CircleDialogError? = null,
        val ratingEventId: String? = null,
    )

    private val local = MutableStateFlow(Local())

    private val minuteTicker = flow {
        while (true) {
            emit(clock())
            delay(TICK_INTERVAL_MILLIS)
        }
    }

    /** Son 24 saatin depremleri (önbellekten); uygun olanı ayarlar ve saatle seçilir. */
    private val recentQuakes = earthquakeRepository.observeEarthquakes(
        EarthquakeQuery(
            sinceMillis = clock() - FeltEligibilityChecker.WINDOW_MILLIS,
            minMagnitude = EarthquakeSyncPolicy.MIN_MAGNITUDE,
            province = null,
        ),
    )

    val uiState: StateFlow<FamilyCircleUiState> = combine(
        circleRepository.observe(),
        settingsRepository.settings,
        minuteTicker,
        local,
        recentQuakes,
    ) { circle, settings, now, local, quakes ->
        val respondable = quakes
            .filter { FeltEligibilityChecker.check(it, settings, now) == FeltEligibility.ELIGIBLE }
            .map { RespondableQuake(it.eventId, FeltEligibilityChecker.label(it), it.timeMillis) }
        FamilyCircleUiState(
            circle = circle,
            displayName = settings.displayName,
            nowMillis = now,
            isBusy = local.isBusy,
            message = local.message,
            dialog = local.dialog,
            dialogError = local.dialogError,
            board = (circle as? CircleState.InCircle)?.let {
                CircleBoardBuilder.build(it.circle, it.members, it.responses, respondable, it.myUid, now)
            },
            ratingEventId = local.ratingEventId,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FamilyCircleUiState(nowMillis = clock()))

    fun openDialog(dialog: CircleDialog) = local.update { it.copy(dialog = dialog, dialogError = null, message = null) }

    fun closeDialog() = local.update { it.copy(dialog = null, dialogError = null) }

    fun dismissMessage() = local.update { it.copy(message = null) }

    /** Görünen ad yoksa [displayNameInput] ile birlikte gelir (pencere sorar). */
    fun create(circleName: String, displayNameInput: String?) {
        val name = circleName.trim()
        val error = when {
            name.isEmpty() -> CircleDialogError.CIRCLE_NAME_EMPTY
            name.length > Circle.NAME_MAX_LENGTH -> CircleDialogError.CIRCLE_NAME_LONG
            else -> displayNameError(displayNameInput)
        }
        if (error != null) return local.update { it.copy(dialogError = error) }
        perform(success = CircleMessage.CREATED) {
            saveDisplayName(displayNameInput)
            circleRepository.create(name)
        }
    }

    fun join(code: String, displayNameInput: String?) {
        val error = if (!InviteCode.isValid(InviteCode.normalize(code))) {
            CircleDialogError.CODE_INVALID
        } else {
            displayNameError(displayNameInput)
        }
        if (error != null) return local.update { it.copy(dialogError = error) }
        perform(success = CircleMessage.JOINED) {
            saveDisplayName(displayNameInput)
            circleRepository.join(code)
        }
    }

    fun openRatingSheet(eventId: String) = local.update { it.copy(ratingEventId = eventId, message = null) }

    fun dismissRatingSheet() = local.update { it.copy(ratingEventId = null) }

    /**
     * Bir depreme yanıt (12c/12d): hissedilme kaydı + çember, konumla. "Yardım lazım" bu ekrandan
     * değil Yardım ekranından gönderilir.
     */
    fun respond(eventId: String, response: QuakeResponse) {
        if (local.value.isBusy) return
        local.update { it.copy(isBusy = true, message = null, ratingEventId = null) }
        viewModelScope.launch {
            val result = responder.respond(eventId, response, withLocation = true)
            val message = when {
                result.felt == FeltSubmitResult.NO_HOME -> CircleMessage.NO_HOME
                result.circle == CircleResult.OK -> CircleMessage.RESPONSE_SENT
                result.circle == CircleResult.QUEUED -> CircleMessage.QUEUED
                else -> CircleMessage.FAILED
            }
            local.update { it.copy(isBusy = false, message = message) }
        }
    }

    fun leave() = perform(success = CircleMessage.LEFT) { circleRepository.leave() }

    fun deleteCircle() = perform(success = CircleMessage.DELETED) { circleRepository.deleteCircle() }

    fun removeMember(uid: String) = perform(success = CircleMessage.REMOVED) { circleRepository.removeMember(uid) }

    private fun perform(success: CircleMessage, action: suspend () -> CircleResult) {
        if (local.value.isBusy) return
        local.update { it.copy(isBusy = true, message = null) }
        viewModelScope.launch {
            val result = action()
            local.update {
                it.copy(
                    isBusy = false,
                    message = result.toMessage(success),
                    // Başarıda pencere kapanır; hata pencerede değil mesajda gösterilir.
                    dialog = null,
                    dialogError = null,
                )
            }
        }
    }

    private fun displayNameError(input: String?): CircleDialogError? {
        if (input == null) return null
        return when ((DisplayName.validate(input) as? DisplayName.Result.Invalid)?.error) {
            DisplayName.Error.TOO_SHORT -> CircleDialogError.DISPLAY_NAME_SHORT
            DisplayName.Error.TOO_LONG -> CircleDialogError.DISPLAY_NAME_LONG
            null -> null
        }
    }

    private suspend fun saveDisplayName(input: String?) {
        val valid = input?.let { DisplayName.validate(it) as? DisplayName.Result.Valid } ?: return
        settingsRepository.setDisplayName(valid.name)
    }

    private fun CircleResult.toMessage(success: CircleMessage): CircleMessage = when (this) {
        CircleResult.OK -> success
        CircleResult.QUEUED -> CircleMessage.QUEUED
        CircleResult.INVALID_CODE -> CircleMessage.INVALID_CODE
        CircleResult.ALREADY_IN_CIRCLE -> CircleMessage.ALREADY_IN_CIRCLE
        CircleResult.JOIN_REJECTED -> CircleMessage.JOIN_REJECTED
        // Ad pencerede sorulduğu için normalde gelmez.
        CircleResult.NO_DISPLAY_NAME, CircleResult.NOT_IN_CIRCLE, CircleResult.FAILED -> CircleMessage.FAILED
    }

    companion object {
        private const val TICK_INTERVAL_MILLIS = 60_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = sarsintiApplication().container
                FamilyCircleViewModel(
                    circleRepository = container.circleRepository,
                    settingsRepository = container.settingsRepository,
                    earthquakeRepository = container.earthquakeRepository,
                    responder = container.earthquakeResponder,
                )
            }
        }
    }
}
