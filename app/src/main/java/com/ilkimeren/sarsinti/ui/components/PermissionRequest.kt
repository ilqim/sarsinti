package com.ilkimeren.sarsinti.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/**
 * Çalışma zamanı izni isteği (17g, izin reddi senaryoları). Kullanıcı bir izni iki kez reddedince
 * Android izin penceresini bir daha göstermez ve isteği anında reddeder; kullanıcı düğmeye bastığında
 * hiçbir şey olmuyormuş gibi görünür. Ret pencere gösterilemeyecek kadar çabuk geldiyse (pencere hiç
 * açılmadıysa) telefonun ilgili ayar sayfası açılır ([settingsIntent]); kullanıcı izni oradan verir.
 *
 * Dönen işlev isteği başlatır. [onResult] izin (izinlerden en az biri) verildiyse `true` alır.
 */
@Composable
fun rememberPermissionRequest(
    permissions: Array<String>,
    settingsIntent: (Context) -> Intent = ::appDetailsSettingsIntent,
    onResult: (granted: Boolean) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val currentOnResult by rememberUpdatedState(onResult)
    val launchedAt = remember { longArrayOf(0L) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        val granted = results.values.any { it }
        val answeredInstantly = SystemClock.elapsedRealtime() - launchedAt[0] < INSTANT_DENIAL_MILLIS
        if (!granted && answeredInstantly) {
            runCatching { context.startActivity(settingsIntent(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        currentOnResult(granted)
    }
    return {
        launchedAt[0] = SystemClock.elapsedRealtime()
        launcher.launch(permissions)
    }
}

/** İnsanın pencereyi görüp "İzin verme"ye basması bundan uzun sürer; daha kısa ret pencere açılmadı demektir. */
private const val INSTANT_DENIAL_MILLIS = 350L

/** Uygulamanın telefon ayarlarındaki sayfası (izinler buradan açılır). */
fun appDetailsSettingsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))

/** Uygulamanın bildirim ayarları sayfası (Android 8+). */
fun appNotificationSettingsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

/** Konum izinleri (yaklaşık konum yeterli; tam konum verilirse daha iyi). */
val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)
