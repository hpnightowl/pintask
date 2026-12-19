package com.hpnightowl.pintask.reminder

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.hpnightowl.pintask.data.model.AppData
import com.hpnightowl.pintask.data.model.Urgency
import com.hpnightowl.pintask.data.model.toLocalDate
import com.hpnightowl.pintask.data.model.urgency
import com.hpnightowl.pintask.reminder.ReminderScheduler.REMIND_AT
import kotlinx.coroutines.flow.first
import kotlinx.datetime.toJavaLocalDate
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

private val Context.reminderStore: DataStore<Preferences> by preferencesDataStore(
    "pintask_reminders"
)
private val REMINDED = stringSetPreferencesKey("reminded")

object ReminderScheduler {
    const val TAG = "pintask_reminder"
    const val KEY_LIST_ID = "list_id"
    const val KEY_TASK_ID = "task_id"
    const val KEY_DUE = "due"

    private const val LEAD_DAYS = 1L
    private val REMIND_AT = LocalTime.of(9, 0)

    private fun reminderKey(taskId: String, dueDate: Long) = "$taskId:$dueDate"

    suspend fun reconcile(context: Context, data: AppData) {
        val reminded = context.reminderStore.data.first()[REMINDED] ?: emptySet()
        val wm = WorkManager.getInstance(context)
        wm.cancelAllWorkByTag(TAG)
        val now = System.currentTimeMillis()

        val liveKeys = mutableSetOf<String>()
        data.lists.forEach { list ->
            list.tasks.forEach { task ->
                val due = task.dueDate
                if (task.isDone || due == null || task.urgency() == Urgency.OVERDUE) return@forEach
                val key = reminderKey(task.id, due)
                liveKeys += key
                if (key in reminded) return@forEach

                val delay = (reminderTriggerAt(due, now) - now).coerceAtLeast(10_000L)
                val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                    .setInitialDelay(
                        delay,
                        TimeUnit.MILLISECONDS
                    ).addTag(TAG)
                    .setInputData(
                        Data
                            .Builder()
                            .putString(KEY_LIST_ID, list.id)
                            .putString(KEY_TASK_ID, task.id)
                            .putLong(KEY_DUE, due)
                            .build()
                    ).build()
                wm.enqueueUniqueWork("$TAG:${task.id}", ExistingWorkPolicy.REPLACE, request)
            }
        }

        val pruned = reminded intersect liveKeys
        if (pruned != reminded) context.reminderStore.edit { it[REMINDED] = pruned }
    }

    suspend fun markRemindedIfNew(context: Context, taskId: String, dueDate: Long): Boolean {
        val key = reminderKey(taskId, dueDate)
        var added = false
        context.reminderStore.edit { prefs ->
            val current = prefs[REMINDED] ?: emptySet()
            if (key !in current) {
                prefs[REMINDED] = current + key
                added = true
            }
        }
        return added
    }

    private fun reminderTriggerAt(dueDate: Long, now: Long): Long {
        val due: LocalDate = dueDate.toLocalDate().toJavaLocalDate()
        val lead = epochMillisAtRemindTime(due.minusDays(LEAD_DAYS))
        if (lead > now) return lead
        val onDueDay = epochMillisAtRemindTime(due)
        return if (onDueDay > now) onDueDay else now
    }

    private fun epochMillisAtRemindTime(date: LocalDate): Long = date
        .atTime(REMIND_AT)
        .atZone(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
}
