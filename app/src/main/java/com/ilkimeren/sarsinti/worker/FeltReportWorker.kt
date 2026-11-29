package com.ilkimeren.sarsinti.worker

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.ilkimeren.sarsinti.SarsintiApplication
import com.ilkimeren.sarsinti.data.repository.CircleResult
import com.ilkimeren.sarsinti.data.repository.FeltSubmitResult
import com.ilkimeren.sarsinti.data.repository.QuakeResponse

/**
 * Bildirimdeki [Hissetmedim] düğmesi (11): uygulamayı açmadan `felt=false` kaydı gönderir; çemberdeyse
 * Aile Çemberi'ne de "Hissetmedi" yazar (12c, konumsuz). İnternet gelince çalışır; başarısız olursa
 * birkaç kez yeniden dener.
 */
class FeltReportWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val eventId = inputData.getString(KEY_EVENT_ID) ?: return Result.failure()
        val responder = (applicationContext as SarsintiApplication).container.earthquakeResponder
        val result = responder.respond(eventId, QuakeResponse.NotFelt, withLocation = false)
        val circleFailed = result.circle == CircleResult.FAILED
        return when {
            result.felt == FeltSubmitResult.NO_HOME -> Result.failure()
            result.felt == FeltSubmitResult.FAILED || circleFailed -> {
                Log.w(TAG, "Hissetmedim gönderilemedi (deneme $runAttemptCount)")
                if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
            }
            else -> Result.success()
        }
    }

    companion object {
        private const val TAG = "FeltReportWorker"
        private const val KEY_EVENT_ID = "eventId"
        private const val MAX_ATTEMPTS = 3

        fun enqueueNotFelt(context: Context, eventId: String) {
            val request = OneTimeWorkRequestBuilder<FeltReportWorker>()
                .setInputData(workDataOf(KEY_EVENT_ID to eventId))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork("felt-$eventId", ExistingWorkPolicy.REPLACE, request)
        }
    }
}
