package com.ilkimeren.sarsinti.worker

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ilkimeren.sarsinti.SarsintiApplication
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Bildirimlerin yedek yolu (bağlam 3.6): yaklaşık 15 dakikada bir (Android'in izin verdiği en kısa
 * süre; pil tasarrufunda daha seyrek) AFAD'ı kontrol eder ve kurala uyan yeni depremleri bildirir.
 */
class EarthquakeCheckWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val checker = (applicationContext as SarsintiApplication).container.earthquakeAlertChecker
        return try {
            checker.check()
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            // 18 (cihazda görüldü): Result.retry() WorkManager'ın katlanan ertelemesini başlatıyordu
            // (30 sn, 1 dk, 2 dk … en çok 5 saat; sayaç ancak başarıyla sıfırlanır). Art arda birkaç ağ
            // hatasından sonra kontrol saatte bire, daha seyreğe düşüyordu (cihazda 64 dk ölçüldü).
            // Depo bir kontrolde zaten 3 kez deniyor; sonraki deneme normal 15 dakikalık düzende gelir.
            Log.w(TAG, "AFAD'a ulaşılamadı, sonraki periyotta yeniden denenecek", e)
            Result.success()
        } catch (e: Exception) {
            // Beklenmeyen yanıt: bir sonraki periyotta yeniden denenir.
            Log.w(TAG, "Deprem kontrolü başarısız", e)
            Result.success()
        }
    }

    private companion object {
        const val TAG = "EarthquakeCheckWorker"
    }
}

/** Deprem kontrolünün zamanlanması. */
class EarthquakeCheckScheduler(context: Context) {

    private val workManager = WorkManager.getInstance(context.applicationContext)

    private val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /** Uygulama her açıldığında çağrılır; zaten zamanlanmışsa dokunulmaz. */
    fun schedule() {
        val request = PeriodicWorkRequestBuilder<EarthquakeCheckWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Geliştirici araçları: kontrolü hemen (internet varsa) bir kez çalıştırır. */
    fun runNow() {
        val request = OneTimeWorkRequestBuilder<EarthquakeCheckWorker>()
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniqueWork(ONE_TIME_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    private companion object {
        const val PERIODIC_WORK = "earthquake-check"
        const val ONE_TIME_WORK = "earthquake-check-now"
    }
}
