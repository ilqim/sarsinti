package com.ilkimeren.sarsinti.ui.statistics

import com.ilkimeren.sarsinti.data.model.EarthquakeStatistics
import com.ilkimeren.sarsinti.data.model.StatisticsPeriod

/** İstatistik ekranının durumu. */
data class StatisticsUiState(
    val period: StatisticsPeriod = StatisticsPeriod.LAST_7_DAYS,
    /** Önbellek okunana kadar `null`. */
    val statistics: EarthquakeStatistics? = null,
)
