package com.hpnightowl.pintask.water

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.hpnightowl.pintask.MainActivity
import com.hpnightowl.pintask.R
import com.hpnightowl.pintask.data.model.WaterData
import com.hpnightowl.pintask.data.model.WaterRules
import com.hpnightowl.pintask.notification.PinNotificationManager
import com.hpnightowl.pintask.receiver.WaterActionReceiver
import kotlinx.datetime.TimeZoneContext

/** The water reminder (heads-up, optionally full-screen) and the ongoing progress notification. */
object WaterNotifications {
    const val REMINDER_CHANNEL_ID = "pintask_water"
    const val REMINDER_ID = 0x5741_0001
    const val PINNED_ID = 0x5741_0002

    private fun nm(context: Context) = context.getSystemService(NotificationManager::class.java)

    private fun ensureReminderChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = nm(context)
        if (nm.getNotificationChannel(REMINDER_CHANNEL_ID) != null) return
        nm.createNotificationChannel(
            NotificationChannel(
                REMINDER_CHANNEL_ID,
                context.getString(R.string.water_channel_name),
                // HIGH makes it a heads-up notification, and is required for a full-screen intent.
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = context.getString(R.string.water_channel_desc) }
        )
    }

    /**
     * Whether a full-screen intent will be honoured. From Android 14 the system grants this by
     * default only to calling and alarm apps; others need the user to allow it in Settings, and
     * the notification falls back to heads-up until then.
     */
    fun canUseFullScreen(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || nm(context).canUseFullScreenIntent()

    private fun todayTotal(data: WaterData): Int {
        val zone = TimeZoneContext.System.currentTimeZone()
        return WaterRules.totalOn(data, WaterRules.dateOf(System.currentTimeMillis(), zone), zone)
    }

    private fun openApp(context: Context, requestCode: Int): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode,
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_IMMUTABLE
    )

    private fun action(context: Context, action: String, requestCode: Int): PendingIntent = PendingIntent.getBroadcast(
        context,
        requestCode,
        Intent(context, WaterActionReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun postReminder(context: Context, data: WaterData) {
        ensureReminderChannel(context)
        val settings = data.settings
        val builder = NotificationCompat
            .Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_water_drop)
            .setColor(ContextCompat.getColor(context, R.color.notif_icon_tint))
            .setContentTitle(context.getString(R.string.water_notif_title))
            .setContentText(context.getString(R.string.water_notif_text, todayTotal(data), settings.goalMl))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openApp(context, REMINDER_ID))
            .addAction(
                R.drawable.ic_water_drop,
                context.getString(R.string.water_notif_add, settings.glassMl),
                action(context, WaterActionReceiver.ACTION_ADD, REMINDER_ID + 10)
            ).addAction(
                0,
                context.getString(R.string.water_notif_snooze),
                action(context, WaterActionReceiver.ACTION_SNOOZE, REMINDER_ID + 11)
            )
        if (settings.fullScreen && canUseFullScreen(context)) {
            val alert = PendingIntent.getActivity(
                context,
                REMINDER_ID + 12,
                Intent(context, WaterAlertActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION
                ),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.setFullScreenIntent(alert, true)
        }
        nm(context).notify(REMINDER_ID, builder.build())
    }

    fun cancelReminder(context: Context) = nm(context).cancel(REMINDER_ID)

    /** Shows, refreshes or removes the ongoing progress notification to match [data]. */
    fun updatePinned(context: Context, data: WaterData) {
        val settings = data.settings
        if (!settings.pinned) {
            nm(context).cancel(PINNED_ID)
            return
        }
        PinNotificationManager.ensureChannel(context)
        val total = todayTotal(data)
        val left = settings.goalMl - total
        val notification = NotificationCompat
            .Builder(context, PinNotificationManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_water_drop)
            .setColor(ContextCompat.getColor(context, R.color.notif_icon_tint))
            .setContentTitle(context.getString(R.string.water_pinned_title, total, settings.goalMl))
            .setContentText(
                if (left <= 0) {
                    context.getString(R.string.water_pinned_done)
                } else {
                    context.getString(R.string.water_pinned_left, left)
                }
            ).setProgress(settings.goalMl, total.coerceAtMost(settings.goalMl), false)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openApp(context, PINNED_ID))
            .addAction(
                R.drawable.ic_water_drop,
                context.getString(R.string.water_notif_add, settings.glassMl),
                action(context, WaterActionReceiver.ACTION_ADD, PINNED_ID + 10)
            ).build()
        nm(context).notify(PINNED_ID, notification)
    }
}
