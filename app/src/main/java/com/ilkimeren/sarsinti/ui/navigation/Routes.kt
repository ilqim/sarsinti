package com.ilkimeren.sarsinti.ui.navigation

import kotlinx.serialization.Serializable

// Tür güvenli (type-safe) Navigation Compose rotaları.

// Alt navigasyon sekmeleri
@Serializable data object HomeRoute
@Serializable data object KitRoute

/** Aile Çemberi (12.5'ten beri alt çubukta kendi sekmesi). */
@Serializable data object FamilyCircleRoute

// "Depremler" sekmesi kendi iç grafiğine sahiptir; detaydayken sekme seçili kalır.
// 12.5: harita da bu sekmenin içindedir ("Liste | Harita"); ikisi de aynı detay rotasını açar.
@Serializable data object EarthquakesGraph
@Serializable data object EarthquakesRoute
@Serializable data class EarthquakeDetailRoute(val eventId: String, val openFelt: Boolean = false)

/**
 * Yardım ekranı (12d): sekmelerden bağımsız, her yerden açılır. [send]: yeni "Yardım lazım"
 * basışında `true` (istek gönderilir); açık isteğin "Yardım ekranı" düğmesinde `false` (12.5).
 */
@Serializable data class HelpRoute(val eventId: String, val send: Boolean = true)

// "Daha Fazla" sekmesi kendi iç grafiğine sahiptir; alt ekranlardayken sekme seçili kalır.
@Serializable data object MoreGraph
@Serializable data object MoreRoute
@Serializable data object StatisticsRoute
@Serializable data object AssemblyAreasRoute
@Serializable data object SettingsRoute
@Serializable data object HomeLocationRoute
@Serializable data object HouseholdRoute
@Serializable data object PrivacyRoute
