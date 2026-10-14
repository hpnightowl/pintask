package com.hpnightowl.pintask.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hpnightowl.pintask.appContainer
import com.hpnightowl.pintask.notification.PinNotificationManager

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val listId = inputData.getString(ReminderScheduler.KEY_LIST_ID) ?: return Result.success()
        val taskId = inputData.getString(ReminderScheduler.KEY_TASK_ID) ?: return Result.success()

        val repository = applicationContext.appContainer.taskRepository
        val list = repository.getList(listId) ?: return Result.success()
        val task = list.tasks.find { it.id == taskId } ?: return Result.success()
        val due = task.dueDate
        if (task.isDone || due == null) return Result.success()

        if (!ReminderScheduler.markRemindedIfNew(
                applicationContext,
                taskId,
                due
            )
        ) {
            return Result.success()
        }

        if (!list.isPinned) {
            repository.setPinned(listId, true)
            repository
                .getList(listId)
                ?.let { PinNotificationManager.pinList(applicationContext, it) }
        } else {
            PinNotificationManager.pinList(applicationContext, list)
        }
        PinNotificationManager.postDueReminder(applicationContext, list.name, task)
        return Result.success()
    }
}
