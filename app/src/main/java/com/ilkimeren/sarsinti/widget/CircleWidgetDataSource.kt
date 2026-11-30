package com.ilkimeren.sarsinti.widget

import com.ilkimeren.sarsinti.data.model.CircleBoard
import com.ilkimeren.sarsinti.data.repository.CircleRepository
import com.ilkimeren.sarsinti.data.repository.CircleState
import com.ilkimeren.sarsinti.util.CircleBoardBuilder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Acil durum widget'ının gösterdiği Aile Çemberi durumu (17g). */
sealed interface CircleWidgetData {
    /** Sunucuya henüz ulaşılamadı ya da yükleniyor: yalnızca 112 ve "dokununuz". */
    data object Unknown : CircleWidgetData

    data object NoCircle : CircleWidgetData

    data class InCircle(val board: CircleBoard) : CircleWidgetData
}

/**
 * Aile Çemberi'nin durumu (Ana Sayfa kartıyla aynı hesap: `CircleBoardBuilder`). Firestore dinleyicisi
 * uygulamanın süreci ayaktayken çalışır; yeni yanıt gelince `SarsintiApplication` widget'ı günceller.
 */
class CircleWidgetDataSource(
    circleRepository: CircleRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    val data: Flow<CircleWidgetData> = circleRepository.observe().map { state ->
        when (state) {
            CircleState.Loading, CircleState.Error -> CircleWidgetData.Unknown
            is CircleState.NoCircle -> CircleWidgetData.NoCircle
            is CircleState.InCircle -> CircleWidgetData.InCircle(
                CircleBoardBuilder.build(state.circle, state.members, state.responses, emptyList(), state.myUid, clock()),
            )
        }
    }.distinctUntilChanged()
}
