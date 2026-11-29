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
/**
 * [fromHome] (17): Ana Sayfa'dan açıldıysa geri tuşu Ana Sayfa'ya döner (sekmenin ilk ekranına değil).
 * Aynı alan İstatistikler, Toplanma Alanları ve Konumum rotalarında da var.
 */
@Serializable data class EarthquakeDetailRoute(val eventId: String, val openFelt: Boolean = false, val fromHome: Boolean = false)

/**
 * Yardım ekranı (12d): sekmelerden bağımsız, her yerden açılır. [send]: yeni "Yardım lazım"
 * basışında `true` (istek gönderilir); açık isteğin "Yardım ekranı" düğmesinde `false` (12.5).
 */
@Serializable data class HelpRoute(val eventId: String, val send: Boolean = true)

// "Daha Fazla" sekmesi kendi iç grafiğine sahiptir; alt ekranlardayken sekme seçili kalır.
@Serializable data object MoreGraph
@Serializable data object MoreRoute
@Serializable data class StatisticsRoute(val fromHome: Boolean = false)
@Serializable data class AssemblyAreasRoute(val fromHome: Boolean = false)
@Serializable data object SettingsRoute
@Serializable data class HomeLocationRoute(val fromHome: Boolean = false)
@Serializable data object HouseholdRoute
@Serializable data object PrivacyRoute

// 17d: Ayarlar'ın alt sayfaları (Samsung Ayarlar gibi).
@Serializable data object NotificationSettingsRoute
@Serializable data object AccountSettingsRoute
@Serializable data object AboutRoute
@Serializable data object DeveloperToolsRoute
