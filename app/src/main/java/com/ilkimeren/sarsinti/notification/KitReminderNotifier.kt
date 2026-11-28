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
import com.ilkimeren.sarsinti.ui.kit.kitItemNameRes
import com.ilkimeren.sarsinti.util.KitReminders

/** Son kullanma bildirimindeki bir satır: şablon maddesi ([templateId]) ya da kullanıcı maddesi ([customName]). */
data class ExpiryAlert(
    val templateId: String?,
    val customName: String?,
    val stage: Int,
)

/** Çanta hatırlatmalarını gösteren taraf (Android'den bağımsız test için arayüz). */
interface KitReminderNotifier {
    /** @return Bildirim gösterildiyse `true`. */
    fun showExpiry(alerts: List<ExpiryAlert>): Boolean
    fun showCheckReminder(): Boolean
}

/** "Çanta hatırlatmaları" kanalı (09). Bildirime dokununca Afet Çantam açılır. */
class AndroidKitReminderNotifier(context: Context) : KitReminderNotifier {

    private val appContext = context.applicationContext

    fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_KIT_REMINDERS,
            appContext.getString(R.string.notification_channel_kit),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = appContext.getString(R.string.notification_channel_kit_desc) }
        appContext.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun showExpiry(alerts: List<ExpiryAlert>): Boolean {
        if (alerts.isEmpty()) return false
        val anyExpired = alerts.any { it.stage == KitReminders.STAGE_EXPIRED }
        val title = appContext.getString(
            if (anyExpired) R.string.kit_reminder_expired_title else R.string.kit_reminder_expiring_title,
        )
        val text = alerts.joinToString("\n") { alert ->
            val name = alert.customName ?: appContext.getString(kitItemNameRes(alert.templateId.orEmpty()))
            appContext.getString(
                when (alert.stage) {
                    KitReminders.STAGE_EXPIRED -> R.string.kit_reminder_line_expired
                    KitReminders.STAGE_7_DAYS -> R.string.kit_reminder_line_7_days
                    else -> R.string.kit_reminder_line_30_days
                },
                name,
            )
        }
        return notify(NOTIFICATION_EXPIRY, title, text)
    }

    override fun showCheckReminder(): Boolean = notify(
        NOTIFICATION_CHECK,
        appContext.getString(R.string.kit_reminder_check_title),
        appContext.getString(R.string.kit_reminder_check_text),
    )

    // İzin areNotificationsEnabled ile kontrol ediliyor; arada geri alınırsa SecurityException yakalanıyor.
    @SuppressLint("MissingPermission")
    private fun notify(id: Int, title: String, text: String): Boolean {
        val manager = NotificationManagerCompat.from(appContext)
        if (!manager.areNotificationsEnabled()) return false
        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_KIT, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            id,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(appContext, CHANNEL_KIT_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text.lineSequence().first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        return try {
            manager.notify(id, notification)
            true
        } catch (e: SecurityException) {
            false
        }
    }

    private companion object {
        const val CHANNEL_KIT_REMINDERS = "kit_reminders"
        const val NOTIFICATION_EXPIRY = 9_001
        const val NOTIFICATION_CHECK = 9_002
    }
}
