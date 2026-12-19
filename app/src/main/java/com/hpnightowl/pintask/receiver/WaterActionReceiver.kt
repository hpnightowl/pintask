package com.hpnightowl.pintask.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hpnightowl.pintask.appContainer
import com.hpnightowl.pintask.data.model.WaterRules
import com.hpnightowl.pintask.water.WaterNotifications
import com.hpnightowl.pintask.water.WaterScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/** The reminder alarm, and the +glass / Snooze notification buttons. */
class WaterActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_CHECK = "com.hpnightowl.pintask.water.CHECK"
        const val ACTION_ADD = "com.hpnightowl.pintask.water.ADD"
        const val ACTION_SNOOZE = "com.hpnightowl.pintask.water.SNOOZE"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()
        scope.launch {
            try {
                withTimeout(8_000L) {
                    val repository = context.appContainer.waterRepository
                    when (action) {
                        ACTION_CHECK -> {
                            WaterScheduler.onCheck(context)
                        }

                        ACTION_ADD -> {
                            WaterNotifications.cancelReminder(context)
                            repository.addDrink()
                        }

                        ACTION_SNOOZE -> {
                            WaterNotifications.cancelReminder(context)
                            repository.setQuietUntil(System.currentTimeMillis() + WaterRules.SNOOZE_MILLIS)
                        }
                    }
                }
            } catch (_: Exception) {
                // A missed tap or check is retried by the next alarm; nothing to surface here.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
