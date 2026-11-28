package com.ilkimeren.sarsinti.ui

/** Bildirime dokununca açılacak yer. */
sealed interface DeepLink {
    /** Depremin detayı (07). */
    data class Earthquake(val eventId: String) : DeepLink

    /** Afet Çantam sekmesi (09: çanta hatırlatmaları). */
    data object Kit : DeepLink
}
