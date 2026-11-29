package com.ilkimeren.sarsinti.ui.circle

import com.ilkimeren.sarsinti.data.model.CircleBoard
import com.ilkimeren.sarsinti.data.repository.CircleState

/** Aile Çemberi ekranının durumu (bağlam 3.8, 12c). */
data class FamilyCircleUiState(
    val circle: CircleState = CircleState.Loading,
    /** `null`: görünen ad belirlenmedi; kurma/katılma penceresinde sorulur. */
    val displayName: String? = null,
    /** "x dk önce" metinleri için; dakikada bir güncellenir. */
    val nowMillis: Long = 0L,
    val isBusy: Boolean = false,
    val message: CircleMessage? = null,
    val dialog: CircleDialog? = null,
    val dialogError: CircleDialogError? = null,
    /** Deprem panosu (12d): çemberdeyken; yoksa `null`. */
    val board: CircleBoard? = null,
    /** Puan paneli açık mı; açıksa hangi deprem için. */
    val ratingEventId: String? = null,
)

sealed interface CircleDialog {
    data object Create : CircleDialog
    data object Join : CircleDialog
    data object ConfirmLeave : CircleDialog
    data object ConfirmDelete : CircleDialog
    data class ConfirmRemove(val uid: String, val name: String?) : CircleDialog
}

enum class CircleDialogError { CIRCLE_NAME_EMPTY, CIRCLE_NAME_LONG, DISPLAY_NAME_SHORT, DISPLAY_NAME_LONG, CODE_INVALID }

enum class CircleMessage {
    CREATED,
    JOINED,
    RESPONSE_SENT,
    QUEUED,
    NO_HOME,
    INVALID_CODE,
    ALREADY_IN_CIRCLE,
    JOIN_REJECTED,
    LEFT,
    DELETED,
    REMOVED,
    FAILED,
}
