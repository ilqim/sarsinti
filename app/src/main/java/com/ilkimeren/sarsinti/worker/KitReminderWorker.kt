package com.ilkimeren.sarsinti.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ilkimeren.sarsinti.SarsintiApplication
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/** Günde bir kez çanta hatırlatmalarını kontrol eder (09). İnternet gerekmez. */
class KitReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val checker = (applicationContext as SarsintiApplication).container.kitReminderChecker
        return try {
            checker.check()
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Çanta hatırlatma kontrolü başarısız", e)
            Result.success()
        }
    }

    private companion object {
        const val TAG = "KitReminderWorker"
    }
}

class KitReminderScheduler(context: Context) {

    private val workManager = WorkManager.getInstance(context.applicationContext)

    /** Uygulama her açıldığında çağrılır; zaten zamanlanmışsa dokunulmaz. */
    fun schedule() {
        val request = PeriodicWorkRequestBuilder<KitReminderWorker>(1, TimeUnit.DAYS).build()
        workManager.enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Geliştirici araçları: kontrolü hemen bir kez çalıştırır. */
    fun runNow() {
        workManager.enqueueUniqueWork(
            ONE_TIME_WORK,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<KitReminderWorker>().build(),
        )
    }

    private companion object {
        const val PERIODIC_WORK = "kit-reminders"
        const val ONE_TIME_WORK = "kit-reminders-now"
    }
}
