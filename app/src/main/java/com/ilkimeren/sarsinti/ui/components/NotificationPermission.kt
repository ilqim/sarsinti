package com.ilkimeren.sarsinti.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/**
 * Bildirim izninin durumu ve isteme işlevi. Android 12 ve altında izin gerekmez (hep verilmiş sayılır).
 * 17g: izin kalıcı olarak reddedildiyse istek telefonun bildirim ayarlarını açar
 * ([rememberPermissionRequest]); oradan dönünce durum yeniden okunur.
 */
class NotificationPermissionState(
    val isGranted: Boolean,
    val request: () -> Unit,
)

@Composable
fun rememberNotificationPermission(): NotificationPermissionState {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(isNotificationPermissionGranted(context)) }
    val launch = rememberPermissionRequest(
        permissions = arrayOf(NOTIFICATION_PERMISSION),
        settingsIntent = ::appNotificationSettingsIntent,
        onResult = { granted = it },
    )
    // Telefonun ayarlarından dönünce (izin orada açılmış ya da kapatılmış olabilir).
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = isNotificationPermissionGranted(context) }
    return NotificationPermissionState(
        isGranted = granted,
        request = { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) launch() },
    )
}

private const val NOTIFICATION_PERMISSION = "android.permission.POST_NOTIFICATIONS"

fun isNotificationPermissionGranted(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
