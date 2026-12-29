package com.yoroz.agent.data.work

import android.content.Context
import androidx.work.*
import com.yoroz.agent.YorozApplication
import com.yoroz.agent.domain.model.TriggerType
import kotlinx.coroutines.flow.first
import java.time.*
import java.util.concurrent.TimeUnit

internal fun dueToday(spec: String, lastRun: Long?, now: ZonedDateTime): Boolean {
    val parts = spec.split(" ")
    val time = parts.getOrNull(1)?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: return false
    val date = now.toLocalDate()
    if (lastRun != null && Instant.ofEpochMilli(lastRun).atZone(now.zone).toLocalDate() >= date) return false
    return now.toLocalTime() >= time && when (parts.first()) {
        "毎日" -> true
        "平日のみ" -> now.dayOfWeek.value <= 5
        "毎週月曜" -> now.dayOfWeek == DayOfWeek.MONDAY
        else -> false
    }
}

class AutomationTriggerWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_TRIGGER_ID) ?: return Result.failure()
        val repo = (applicationContext as YorozApplication).container.repository
        val trigger = repo.observeTriggers().first().find { it.triggerId == id } ?: return Result.success()
        if (trigger.enabled && trigger.triggerType == TriggerType.CRON &&
            dueToday(trigger.scheduleSpec, trigger.lastRunAt, ZonedDateTime.now())) {
            repo.triggerManualAutomation(id)
        }
        return Result.success()
    }

    companion object {
        const val KEY_TRIGGER_ID = "trigger_id"
        fun schedulePeriodicCheck(context: Context, triggerId: String) {
            val request = PeriodicWorkRequestBuilder<AutomationTriggerWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInputData(workDataOf(KEY_TRIGGER_ID to triggerId)).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "yoroz_trigger_$triggerId", ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        fun cancel(context: Context, triggerId: String) {
            WorkManager.getInstance(context).cancelUniqueWork("yoroz_trigger_$triggerId")
        }
    }
}
