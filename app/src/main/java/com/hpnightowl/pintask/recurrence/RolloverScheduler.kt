package com.hpnightowl.pintask.recurrence

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object RolloverScheduler {
    private const val WORK_NAME = "pintask_rollover"
    private const val PAST_MIDNIGHT_MINUTES = 1L

    fun ensureScheduled(context: Context) = enqueue(context, ExistingWorkPolicy.KEEP)

    fun reschedule(context: Context) = enqueue(context, ExistingWorkPolicy.REPLACE)

    private fun enqueue(context: Context, policy: ExistingWorkPolicy) {
        val request = OneTimeWorkRequestBuilder<RolloverWorker>()
            .setInitialDelay(
                delayToNextMidnightMillis(),
                TimeUnit.MILLISECONDS
            ).build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy, request)
    }

    private fun delayToNextMidnightMillis(now: Long = System.currentTimeMillis()): Long {
        val zone = ZoneId.systemDefault()
        val target =
            LocalDate
                .now(zone)
                .plusDays(1)
                .atStartOfDay(zone)
                .plusMinutes(PAST_MIDNIGHT_MINUTES)
                .toInstant()
                .toEpochMilli()
        return (target - now).coerceAtLeast(TimeUnit.MINUTES.toMillis(1))
    }
}
