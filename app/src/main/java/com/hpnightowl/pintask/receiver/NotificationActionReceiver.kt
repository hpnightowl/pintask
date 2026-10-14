package com.hpnightowl.pintask.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hpnightowl.pintask.appContainer
import com.hpnightowl.pintask.notification.PinNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class NotificationActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_TOGGLE_TASK = "com.hpnightowl.pintask.ACTION_TOGGLE_TASK"
        const val ACTION_PAGE_NEXT = "com.hpnightowl.pintask.ACTION_PAGE_NEXT"
        const val ACTION_PAGE_PREV = "com.hpnightowl.pintask.ACTION_PAGE_PREV"
        const val EXTRA_LIST_ID = "list_id"
        const val EXTRA_TASK_ID = "task_id"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val listId = intent.getStringExtra(EXTRA_LIST_ID) ?: return
        val pendingResult = goAsync()

        scope.launch {
            try {
                withTimeout(8_000L) {
                    val repository = context.appContainer.taskRepository
                    when (intent.action) {
                        ACTION_TOGGLE_TASK -> {
                            val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return@withTimeout
                            repository.toggleTask(listId, taskId)
                        }

                        ACTION_PAGE_NEXT -> {
                            repository.advancePage(listId, +1)
                        }

                        ACTION_PAGE_PREV -> {
                            repository.advancePage(listId, -1)
                        }

                        else -> {
                            return@withTimeout
                        }
                    }
                    repository
                        .getList(listId)
                        ?.let { PinNotificationManager.updateList(context, it) }
                }
            } catch (e: Exception) {
                // Later I will add
            } finally {
                pendingResult.finish()
            }
        }
    }
}
