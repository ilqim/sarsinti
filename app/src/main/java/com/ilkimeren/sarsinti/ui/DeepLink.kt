package com.ilkimeren.sarsinti.ui

/** Bildirime dokununca açılacak yer. */
sealed interface DeepLink {
    /** Depremin detayı (07); [openFelt] bildirimdeki [Hissettim] ile puan panelini açar (11). */
    data class Earthquake(val eventId: String, val openFelt: Boolean = false) : DeepLink

    /** Afet Çantam sekmesi (09: çanta hatırlatmaları). */
    data object Kit : DeepLink
}
