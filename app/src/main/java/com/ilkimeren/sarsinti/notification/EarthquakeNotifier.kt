package com.ilkimeren.sarsinti.notification

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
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
            data = intentData(earthquake.eventId, ACTION_OPEN)
            putExtra(MainActivity.EXTRA_EVENT_ID, earthquake.eventId)
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            earthquake.eventId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(appContext, CHANNEL_EARTHQUAKE_ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setWhen(earthquake.timeMillis)
            .setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
        // 12c: [Güvendeyim] [Yardım lazım] [Hissetmedim]. Kayıttaki il/ilçe Konumum'dan geldiği için
        // yalnızca Konumum varsa (uzaklık hesaplanabildiyse). Bildirim kurala uyan ve 3 saatten yeni
        // depremler için olduğundan yanıt penceresi (24 saat) her zaman açıktır.
        if (alert.distanceKm != null) {
            builder.setStyle(
                NotificationCompat.BigTextStyle().bigText("$text\n${appContext.getString(R.string.felt_notification_hint)}"),
            )
            addResponseActions(builder, earthquake.eventId)
        }

        return try {
            manager.notify(notificationId(earthquake.eventId), builder.build())
            true
        } catch (e: SecurityException) {
            // Android 13+: bildirim izni bu arada geri alınmış olabilir.
            false
        }
    }

    private fun addResponseActions(builder: NotificationCompat.Builder, eventId: String) {
        fun openApp(extra: String, requestCode: Int, action: String): PendingIntent = PendingIntent.getActivity(
            appContext,
            eventId.hashCode() + requestCode,
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                data = intentData(eventId, action)
                putExtra(MainActivity.EXTRA_EVENT_ID, eventId)
                putExtra(extra, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // Güvendeyim ve Yardım lazım uygulamayı açar (puan paneli / konum ve 112 için ön planda olmalı).
        val safe = openApp(MainActivity.EXTRA_OPEN_FELT, REQUEST_SAFE, ACTION_SAFE)
        val help = openApp(MainActivity.EXTRA_REQUEST_HELP, REQUEST_HELP, ACTION_HELP)
        val notFeltIntent = Intent(appContext, FeltActionReceiver::class.java)
            .setData(intentData(eventId, ACTION_NOT_FELT))
            .putExtra(FeltActionReceiver.EXTRA_EVENT_ID, eventId)
        val notFelt = PendingIntent.getBroadcast(
            appContext,
            eventId.hashCode() + REQUEST_NOT_FELT,
            notFeltIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        builder
            .addAction(0, appContext.getString(R.string.felt_action_safe), safe)
            .addAction(0, appContext.getString(R.string.felt_action_help), help)
            .addAction(0, appContext.getString(R.string.felt_action_not_felt), notFelt)
    }

    companion object {
        const val CHANNEL_EARTHQUAKE_ALERTS = "earthquake_alerts"
        private const val REQUEST_SAFE = 1
        private const val REQUEST_NOT_FELT = 2
        private const val REQUEST_HELP = 3

        private const val ACTION_OPEN = "open"
        private const val ACTION_SAFE = "safe"
        private const val ACTION_HELP = "help"
        private const val ACTION_NOT_FELT = "not-felt"

        /**
         * 18a bulgusu (v1.0.1): Android `PendingIntent`'leri istek kodu ve `Intent`'in eylem/adres/bileşen
         * bilgisiyle ayırt eder, ek bilgileri (`extras`) değil. AFAD kimlikleri ardışık olduğundan
         * `eventId.hashCode() + n` istek kodları komşu depremlerin bağlantılarıyla çakışıp birbirinin
         * üzerine yazabiliyordu (dokununca yanlış deprem). Her bağlantıya depreme ve düğmeye özel bir
         * adres verilerek bağlantılar birbirinden ayrılır.
         */
        private fun intentData(eventId: String, action: String): Uri = Uri.Builder()
            .scheme("sarsinti")
            .authority("earthquake")
            .appendPath(eventId)
            .appendPath(action)
            .build()

        fun notificationId(eventId: String): Int = eventId.hashCode()
    }
}
