package com.ilkimeren.sarsinti.notification

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.ilkimeren.sarsinti.MainActivity
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.components.formatDistanceKm
import com.ilkimeren.sarsinti.ui.components.formatMagnitude
import com.ilkimeren.sarsinti.util.AlertReason
import com.ilkimeren.sarsinti.util.EarthquakeAlert

/** Bildirimi gösteren taraf; [EarthquakeAlertChecker] bunu tanır (Android'den bağımsız test için arayüz). */
fun interface AlertNotifier {
    /** @return Bildirim gösterildiyse `true` (izin yoksa ya da bildirimler kapalıysa `false`). */
    fun show(alert: EarthquakeAlert): Boolean
}

/**
 * Deprem bildirimleri (bağlam 3.6): "Deprem uyarıları" kanalı, yüksek öncelik. Bildirime dokununca
 * uygulama o depremin detayıyla açılır ([MainActivity.EXTRA_EVENT_ID]).
 */
class EarthquakeNotifier(context: Context) : AlertNotifier {

    private val appContext = context.applicationContext

    /** Kanal bir kez oluşturulur; varsa dokunulmaz (kullanıcının kanal ayarları korunur). */
    fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_EARTHQUAKE_ALERTS,
            appContext.getString(R.string.notification_channel_alerts),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { description = appContext.getString(R.string.notification_channel_alerts_desc) }
        appContext.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    // İzin areNotificationsEnabled ile kontrol ediliyor; arada geri alınırsa SecurityException yakalanıyor.
    @SuppressLint("MissingPermission")
    override fun show(alert: EarthquakeAlert): Boolean {
        val manager = NotificationManagerCompat.from(appContext)
        if (!manager.areNotificationsEnabled()) return false

        val earthquake = alert.earthquake
        val place = listOfNotNull(earthquake.district, earthquake.province).joinToString(", ")
            .ifBlank { earthquake.location }
            .ifBlank { appContext.getString(R.string.earthquake_unknown_location) }
        val title = appContext.getString(R.string.alert_title, formatMagnitude(earthquake.magnitude), place)
        val distance = alert.distanceKm?.let { formatDistanceKm(it) }
        val text = when {
            alert.reason == AlertReason.FOLLOWED_PROVINCE && distance != null ->
                appContext.getString(R.string.alert_text_followed_with_distance, earthquake.province, distance)
            alert.reason == AlertReason.FOLLOWED_PROVINCE ->
                appContext.getString(R.string.alert_text_followed, earthquake.province)
            else -> appContext.getString(R.string.alert_text_near, distance)
        }

        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_EVENT_ID, earthquake.eventId)
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            earthquake.eventId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_EARTHQUAKE_ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setWhen(earthquake.timeMillis)
            .setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            manager.notify(earthquake.eventId.hashCode(), notification)
            true
        } catch (e: SecurityException) {
            // Android 13+: bildirim izni bu arada geri alınmış olabilir.
            false
        }
    }

    companion object {
        const val CHANNEL_EARTHQUAKE_ALERTS = "earthquake_alerts"
    }
}
