package com.ilkimeren.sarsinti.ui.navigation

import kotlinx.serialization.Serializable

// Tür güvenli (type-safe) Navigation Compose rotaları.

// Alt navigasyon sekmeleri
@Serializable data object HomeRoute
@Serializable data object KitRoute

// "Depremler" sekmesi kendi iç grafiğine sahiptir; detaydayken sekme seçili kalır.
@Serializable data object EarthquakesGraph
@Serializable data object EarthquakesRoute
@Serializable data class EarthquakeDetailRoute(val eventId: String, val openFelt: Boolean = false)

/** Yardım ekranı (12d): sekmelerden bağımsız, her yerden açılır. */
@Serializable data class HelpRoute(val eventId: String)

// "Harita" sekmesi de iç grafiğe sahiptir; detay buradan açılınca Harita sekmesi seçili kalır.
// Aynı rota sınıfı iki grafikte kullanılamadığı için ayrı bir detay rotası var; ikisi de `eventId` taşır.
@Serializable data object MapGraph
@Serializable data object MapRoute
@Serializable data class MapEarthquakeDetailRoute(val eventId: String)

// "Daha Fazla" sekmesi kendi iç grafiğine sahiptir; alt ekranlardayken sekme seçili kalır.
@Serializable data object MoreGraph
@Serializable data object MoreRoute
@Serializable data object StatisticsRoute
@Serializable data object FamilyCircleRoute
@Serializable data object AssemblyAreasRoute
@Serializable data object SettingsRoute
@Serializable data object HomeLocationRoute
@Serializable data object HouseholdRoute
@Serializable data object PrivacyRoute
