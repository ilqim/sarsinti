package com.ilkimeren.sarsinti.ui.navigation

import kotlinx.serialization.Serializable

// Tür güvenli (type-safe) Navigation Compose rotaları.
// Parametreli rotalar (ör. deprem detayı) ilgili oturumda `data class` olarak eklenir.

// Alt navigasyon sekmeleri
@Serializable data object HomeRoute
@Serializable data object EarthquakesRoute
@Serializable data object MapRoute
@Serializable data object KitRoute

// "Daha Fazla" sekmesi kendi iç grafiğine sahiptir; alt ekranlardayken sekme seçili kalır.
@Serializable data object MoreGraph
@Serializable data object MoreRoute
@Serializable data object StatisticsRoute
@Serializable data object FamilyCircleRoute
@Serializable data object AssemblyAreasRoute
@Serializable data object SettingsRoute
