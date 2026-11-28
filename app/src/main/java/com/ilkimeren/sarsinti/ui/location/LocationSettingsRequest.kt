package com.ilkimeren.sarsinti.ui.location

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority

/**
 * Cihazın konum servisi kapalıysa Google Play hizmetlerinin "Konum açılsın mı?" iletişim kutusunu
 * gösterir. Konum zaten açıksa ya da iletişim kutusu gösterilemiyorsa (ör. Play hizmetleri yok)
 * doğrudan [onReady] çağrılır; konum servisi kontrolünü o zaman `DeviceLocationSource` yapar.
 *
 * @return Çağrıldığında kontrolü başlatan işlev.
 */
@Composable
fun rememberLocationSettingsRequest(
    onReady: () -> Unit,
    onDeclined: () -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val currentOnReady by rememberUpdatedState(onReady)
    val currentOnDeclined by rememberUpdatedState(onDeclined)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) currentOnReady() else currentOnDeclined()
    }
    return {
        val request = LocationSettingsRequest.Builder()
            .addLocationRequest(LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, INTERVAL_MILLIS).build())
            .setAlwaysShow(true)
            .build()
        LocationServices.getSettingsClient(context)
            .checkLocationSettings(request)
            .addOnSuccessListener { currentOnReady() }
            .addOnFailureListener { error ->
                if (error is ResolvableApiException) {
                    launcher.launch(IntentSenderRequest.Builder(error.resolution).build())
                } else {
                    currentOnReady()
                }
            }
    }
}

private const val INTERVAL_MILLIS = 10_000L
