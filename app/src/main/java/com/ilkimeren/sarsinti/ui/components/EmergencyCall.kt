package com.ilkimeren.sarsinti.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/** Acil çağrı numarası (Türkiye: 112). */
const val EMERGENCY_NUMBER = "112"

/**
 * 112'yi çeviriciye yazar (12c). Arama kişi tarafından başlatılır; arama izni gerekmez.
 * Çevirici yoksa (ör. telefon özelliği olmayan tablet) sessizce geçilir.
 */
fun Context.dialEmergency() {
    try {
        startActivity(
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$EMERGENCY_NUMBER")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    } catch (e: ActivityNotFoundException) {
        // Çevirici yok.
    }
}
