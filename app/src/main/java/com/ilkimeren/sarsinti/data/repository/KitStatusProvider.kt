package com.ilkimeren.sarsinti.data.repository

import com.ilkimeren.sarsinti.data.kit.KitTemplate
import com.ilkimeren.sarsinti.data.model.KitProgress
import com.ilkimeren.sarsinti.util.KitChecklistBuilder
import com.ilkimeren.sarsinti.util.TurkeyTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** Afet çantasının özeti: Ana Sayfa kartı (09) ve widget (16) ortak kullanır. */
data class KitStatus(
    val essential: KitProgress,
    /** 17: Ana Sayfa'da Temel ve Önerilen ayrı çubuklarla gösterilir. */
    val recommended: KitProgress,
    val expiredCount: Int,
    val expiringSoonCount: Int,
) {
    /** Temel malzemelerin yüzdesi (0–100). */
    val essentialPercent: Int get() = Math.round(essential.fraction * 100)
}

/** Hane bilgileri + işaretler + eklenen malzemeler → [KitStatus]. Hane bilgileri girilmediyse `null`. */
class KitStatusProvider(
    settingsRepository: SettingsRepository,
    kitRepository: KitRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    val status: Flow<KitStatus?> = combine(
        settingsRepository.settings,
        kitRepository.itemStates,
        kitRepository.customItems,
    ) { settings, states, custom ->
        val household = settings.household ?: return@combine null
        val checklist = KitChecklistBuilder.build(
            KitTemplate.entries,
            household,
            states,
            custom,
            TurkeyTime.todayEpochDay(clock()),
        )
        KitStatus(checklist.essential, checklist.recommended, checklist.expiredCount, checklist.expiringSoonCount)
    }.distinctUntilChanged()
}
