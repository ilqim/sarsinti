package com.ilkimeren.sarsinti.widget

import com.ilkimeren.sarsinti.data.model.EarthquakeQuery
import com.ilkimeren.sarsinti.data.model.NotificationRule
import com.ilkimeren.sarsinti.data.repository.EarthquakeRepository
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.util.DaySummary
import com.ilkimeren.sarsinti.util.EarthquakeAlert
import com.ilkimeren.sarsinti.util.HomeSummaryCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** Widget'ın gösterdiği her şey (16b). */
data class WidgetData(
    val rule: NotificationRule,
    /** Konumum var mı (yoksa uzaklık kuralı işlemez, yalnızca takip edilen iller). */
    val hasHome: Boolean,
    val followedProvinceCount: Int,
    /** Bildirim kuralına uyan son 7 günün en yeni depremi; yoksa `null`. */
    val match: EarthquakeAlert?,
    /** Büyük boyutta: Türkiye'de son 24 saat (sayı, en büyük, Konumum çevresi). */
    val lastDay: DaySummary,
) {
    /** Konumum da takip edilen il de yoksa kural hiçbir depreme uymaz. */
    val hasRule: Boolean get() = hasHome || followedProvinceCount > 0
}

/**
 * Widget verisi yalnızca cihazdaki önbellekten okunur (internete çıkmaz). Yeni deprem Room'a
 * yazılınca (arka plan kontrolü ya da uygulama içi yenileme) ya da bildirim kuralı, Konumum veya
 * takip edilen iller değişince yeni değer gelir; `SarsintiApplication` bunu dinleyip widget'ı günceller.
 */
class WidgetDataSource(
    earthquakeRepository: EarthquakeRepository,
    settingsRepository: SettingsRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    val data: Flow<WidgetData> = combine(
        earthquakeRepository.observeEarthquakes(EarthquakeQuery.ALL_CACHED),
        settingsRepository.settings,
    ) { list, settings ->
        val now = clock()
        WidgetData(
            rule = settings.notificationRule,
            hasHome = settings.homeLocation != null,
            followedProvinceCount = settings.followedProvinces.size,
            match = HomeSummaryCalculator.latestMatching(list, settings, now),
            // 17: büyük boyutta "çevrenizde" hücresi için Konumum'a 100 km içindekiler de sayılır.
            lastDay = HomeSummaryCalculator.lastDay(list, home = settings.homeLocation, nowMillis = now),
        )
    }.distinctUntilChanged()
}
