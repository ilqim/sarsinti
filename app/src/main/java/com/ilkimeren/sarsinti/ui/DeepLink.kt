package com.ilkimeren.sarsinti.ui

/** Bildirime dokununca açılacak yer. */
sealed interface DeepLink {
    /** Depremin detayı (07); [openFelt] bildirimdeki [Güvendeyim] ile puan panelini açar (11, 12c). */
    data class Earthquake(val eventId: String, val openFelt: Boolean = false) : DeepLink

    /** Bildirimdeki [Yardım lazım] (12d): Yardım ekranı. */
    data class Help(val eventId: String) : DeepLink

    /** Afet Çantam sekmesi (09: çanta hatırlatmaları). */
    data object Kit : DeepLink

    /** Aile Çemberi sekmesi (17g: acil durum widget'ı). */
    data object Circle : DeepLink
}
