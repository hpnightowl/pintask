package com.hpnightowl.pintask.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hpnightowl.pintask.appContainer
import com.hpnightowl.pintask.notification.PinNotificationManager
import com.hpnightowl.pintask.recurrence.RolloverScheduler
import com.hpnightowl.pintask.recurrence.RolloverWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class BootReceiver : BroadcastReceiver() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val validActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED
        )
        if (intent.action !in validActions) return

        val pendingResult = goAsync()
        scope.launch {
            try {
                withTimeout(15_000L) {
                    PinNotificationManager.ensureChannel(context)
                    RolloverWorker.applyRollover(context)
                    RolloverScheduler.reschedule(context)
                    val repository = context.appContainer.taskRepository
                    repository.getPinnedLists().forEach { list ->
                        PinNotificationManager.pinList(context, list)
                    }
                }
            } catch (e: Exception) {
                // Later I will add
            } finally {
                pendingResult.finish()
            }
        }
    }
}
