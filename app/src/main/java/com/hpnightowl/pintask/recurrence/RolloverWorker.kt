package com.hpnightowl.pintask.recurrence

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hpnightowl.pintask.appContainer
import com.hpnightowl.pintask.notification.PinNotificationManager
import com.hpnightowl.pintask.water.WaterScheduler

class RolloverWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        try {
            applyRollover(applicationContext)
        } finally {
            RolloverScheduler.reschedule(applicationContext)
        }
        return Result.success()
    }

    companion object {
        suspend fun applyRollover(context: Context) {
            val changed = context.appContainer.taskRepository.applyRecurrenceRollover()
            changed
                .filter { it.isPinned }
                .forEach { PinNotificationManager.updateList(context, it) }
            // A new day: today's water starts from zero, and reminders follow the new day's pace.
            WaterScheduler.refresh(context)
        }
    }
}
