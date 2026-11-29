package com.ilkimeren.sarsinti.ui.assembly

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.ilkimeren.sarsinti.util.AssemblyAreaPolicy

/** e-Devlet "Acil Toplanma Alanı Sorgulama" hizmeti (AFAD). */
const val EDEVLET_ASSEMBLY_URL = "https://www.turkiye.gov.tr/afet-ve-acil-durum-yonetimi-acil-toplanma-alani-sorgulama"

/** Harita uygulamasında alanı açar (yol tarifi oradan başlar); uygulama yoksa tarayıcıda yol tarifi. */
fun Context.openAssemblyDirections(latitude: Double, longitude: Double, label: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AssemblyAreaPolicy.geoUri(latitude, longitude, label))))
    } catch (e: ActivityNotFoundException) {
        openUrl(AssemblyAreaPolicy.directionsUrl(latitude, longitude))
    }
}

fun Context.openEDevletAssembly() = openUrl(EDEVLET_ASSEMBLY_URL)

private fun Context.openUrl(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: ActivityNotFoundException) {
        // Tarayıcı yok; sessizce geçilir.
    }
}
