package com.yoroz.agent.data.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.yoroz.agent.YorozApplication
import java.util.concurrent.TimeUnit

/**
 * WorkManager worker responsible for executing scheduled AutomationTriggers
 * and synchronizing local offline state without keeping a permanent background WebSocket open.
 */
class AutomationTriggerWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val triggerId = inputData.getString(KEY_TRIGGER_ID) ?: return Result.success()
        val app = applicationContext as? YorozApplication ?: return Result.success()
        return runCatching {
            app.container.repository.triggerManualAutomation(triggerId)
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }

    companion object {
        const val KEY_TRIGGER_ID = "trigger_id"

        fun schedulePeriodicCheck(context: Context, triggerId: String, repeatHours: Long = 6L) {
            val request = PeriodicWorkRequestBuilder<AutomationTriggerWorker>(
                repeatHours.coerceAtLeast(1L),
                TimeUnit.HOURS
            )
                .setInputData(workDataOf(KEY_TRIGGER_ID to triggerId))
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                "yoroz_trigger_$triggerId",
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context, triggerId: String) {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork("yoroz_trigger_$triggerId")
        }
    }
}
