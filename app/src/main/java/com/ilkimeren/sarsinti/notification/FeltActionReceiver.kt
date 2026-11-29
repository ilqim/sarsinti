package com.ilkimeren.sarsinti.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.ilkimeren.sarsinti.worker.FeltReportWorker

/** Deprem bildirimindeki [Hissetmedim] düğmesi (11): bildirimi kapatır, kaydı arka planda gönderir. */
class FeltActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val eventId = intent.getStringExtra(EXTRA_EVENT_ID) ?: return
        NotificationManagerCompat.from(context).cancel(EarthquakeNotifier.notificationId(eventId))
        FeltReportWorker.enqueueNotFelt(context, eventId)
    }

    companion object {
        const val EXTRA_EVENT_ID = "com.ilkimeren.sarsinti.FELT_EVENT_ID"
    }
}
