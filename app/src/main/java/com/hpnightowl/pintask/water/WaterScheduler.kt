package com.hpnightowl.pintask.water

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.hpnightowl.pintask.appContainer
import com.hpnightowl.pintask.data.model.WaterData
import com.hpnightowl.pintask.data.model.WaterRules
import com.hpnightowl.pintask.receiver.WaterActionReceiver
import kotlinx.datetime.TimeZoneContext

/**
 * Keeps one alarm set for the next pace check. Inexact on purpose: a drink reminder a few minutes
 * late is fine, and exact alarms need a permission Play reserves for alarm and calendar apps.
 */
object WaterScheduler {
    private const val REQUEST_CODE = 0x5741

    private fun checkIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, WaterActionReceiver::class.java).setAction(WaterActionReceiver.ACTION_CHECK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** Reschedules the alarm and refreshes the progress notification for [data]. */
    fun apply(context: Context, data: WaterData) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val now = System.currentTimeMillis()
        val next = WaterRules.nextReminderAt(data, now, TimeZoneContext.System.currentTimeZone())
        if (next == null) {
            alarms.cancel(checkIntent(context))
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, maxOf(next, now + 5_000L), checkIntent(context))
        }
        WaterNotifications.updatePinned(context, data)
    }

    /** After boot, at midnight and on app start: alarms do not survive a reboot, and the day turns over. */
    suspend fun refresh(context: Context) = apply(context, context.appContainer.waterRepository.current())

    /** The alarm fired: remind if still behind, then hold off before the next one. */
    suspend fun onCheck(context: Context) {
        val repository = context.appContainer.waterRepository
        val data = repository.current()
        val now = System.currentTimeMillis()
        if (WaterRules.isDue(data, now, TimeZoneContext.System.currentTimeZone())) {
            WaterNotifications.postReminder(context, data)
            // Triggers the repository listener, which schedules the next check.
            repository.setQuietUntil(now + WaterRules.REPEAT_MILLIS)
        } else {
            apply(context, data)
        }
    }
}
