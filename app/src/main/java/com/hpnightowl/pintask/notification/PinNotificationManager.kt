package com.hpnightowl.pintask.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.hpnightowl.pintask.MainActivity
import com.hpnightowl.pintask.R
import com.hpnightowl.pintask.data.model.Task
import com.hpnightowl.pintask.data.model.TaskList
import com.hpnightowl.pintask.data.model.Urgency
import com.hpnightowl.pintask.data.model.dueLabel
import com.hpnightowl.pintask.data.model.isRepeating
import com.hpnightowl.pintask.data.model.rank
import com.hpnightowl.pintask.data.model.urgency
import com.hpnightowl.pintask.domain.repository.TaskRepository
import com.hpnightowl.pintask.receiver.NotificationActionReceiver
import kotlin.math.abs
import kotlin.math.ceil

object PinNotificationManager {
    const val CHANNEL_ID = "pintask_pinned"
    const val REMINDER_CHANNEL_ID = "pintask_reminders"

    private const val REPEAT_GLYPH = "↻"

    private const val DONE_ALPHA = 0.55f
    private const val BASE_PAINT_FLAGS = Paint.ANTI_ALIAS_FLAG
    private const val DONE_PAINT_FLAGS = Paint.ANTI_ALIAS_FLAG or Paint.STRIKE_THRU_TEXT_FLAG

    private val rowIds = intArrayOf(R.id.row0, R.id.row1, R.id.row2, R.id.row3)
    private val chkIds = intArrayOf(R.id.chk0, R.id.chk1, R.id.chk2, R.id.chk3)
    private val txtIds = intArrayOf(R.id.txt0, R.id.txt1, R.id.txt2, R.id.txt3)
    private val badgeIds = intArrayOf(R.id.badge0, R.id.badge1, R.id.badge2, R.id.badge3)

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notif_channel_desc)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        nm.createNotificationChannel(channel)
    }

    private fun ensureReminderChannel(context: Context, nm: NotificationManager) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (nm.getNotificationChannel(REMINDER_CHANNEL_ID) != null) return
        nm.createNotificationChannel(
            NotificationChannel(
                REMINDER_CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = context.getString(R.string.reminder_channel_desc) }
        )
    }

    fun pinList(context: Context, list: TaskList) {
        ensureChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notificationIdFor(list.id), buildNotification(context, list))
    }

    fun postDueReminder(context: Context, listName: String, task: Task) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureReminderChannel(context, nm)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            stableRequestCode("reminder" + task.id),
            openIntent,
            PendingIntent.FLAG_IMMUTABLE
        )
        val relative = when (task.urgency()) {
            Urgency.OVERDUE -> "overdue"
            else -> task.dueLabel()?.lowercase()?.let { "due $it" }
        }
        val text = if (relative != null) "${task.text} · $relative" else task.text
        val notification = NotificationCompat
            .Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_pin_small)
            .setContentTitle(context.getString(R.string.reminder_title))
            .setContentText(text)
            .setSubText(listName)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setColor(ContextCompat.getColor(context, R.color.notif_icon_tint))
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .build()
        nm.notify(stableRequestCode("reminder" + task.id), notification)
    }

    fun unpinList(context: Context, listId: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(notificationIdFor(listId))
    }

    fun updateList(context: Context, list: TaskList) {
        if (!list.isPinned) {
            unpinList(context, list.id)
            return
        }
        pinList(context, list)
    }

    private fun notificationIdFor(listId: String): Int {
        val h = listId.hashCode()
        return if (h == Int.MIN_VALUE) 1001 else abs(h)
    }

    private fun buildNotification(context: Context, list: TaskList): Notification {
        val sorted = list.tasks.sortedWith(compareBy({ it.isDone }, { it.urgency().rank() }))
        val perPage = TaskRepository.TASKS_PER_PAGE
        val totalPages = maxOf(1, ceil(sorted.size.toFloat() / perPage).toInt())
        val page = list.notificationPage.coerceIn(0, totalPages - 1)
        val tasksOnPage = sorted.drop(page * perPage).take(perPage)

        val views = RemoteViews(context.packageName, R.layout.notification_pin_list)

        val done = list.tasks.count { it.isDone }
        val summary = if (list.tasks.isNotEmpty() && done == list.tasks.size) {
            context.getString(R.string.notif_all_done)
        } else {
            context.resources.getQuantityString(
                R.plurals.notif_progress,
                list.tasks.size,
                done,
                list.tasks.size
            )
        }
        views.setTextViewText(R.id.tvListName, list.name)
        views.setTextViewText(R.id.tvProgress, summary)

        rowIds.forEachIndexed { i, rowId ->
            val task = tasksOnPage.getOrNull(i)
            if (task == null) {
                views.setViewVisibility(rowId, View.GONE)
                return@forEachIndexed
            }
            views.setViewVisibility(rowId, View.VISIBLE)
            bindTaskRow(context, views, i, task, list.id)
        }

        bindPagination(context, views, list.id, page, totalPages)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            stableRequestCode(list.id + "open"),
            openIntent,
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat
            .Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_pin_small)
            .setContentTitle(list.name)
            .setContentText(summary)
            .setOngoing(true)
            .setAutoCancel(false)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomBigContentView(views)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setColor(ContextCompat.getColor(context, R.color.notif_icon_tint))
            .setContentIntent(openPi)
            .build()
    }

    private fun bindTaskRow(context: Context, views: RemoteViews, index: Int, task: Task, listId: String) {
        val text = if (task.isRepeating) "$REPEAT_GLYPH ${task.text}" else task.text
        views.setTextViewText(txtIds[index], text)
        views.setImageViewResource(
            chkIds[index],
            if (task.isDone) R.drawable.ic_check_done else R.drawable.ic_check_empty
        )

        views.setInt(
            txtIds[index],
            "setPaintFlags",
            if (task.isDone) DONE_PAINT_FLAGS else BASE_PAINT_FLAGS
        )
        views.setFloat(txtIds[index], "setAlpha", if (task.isDone) DONE_ALPHA else 1f)

        bindDueBadge(views, index, task)

        val toggleIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_TOGGLE_TASK
            putExtra(NotificationActionReceiver.EXTRA_LIST_ID, listId)
            putExtra(NotificationActionReceiver.EXTRA_TASK_ID, task.id)
        }
        views.setOnClickPendingIntent(
            rowIds[index],
            PendingIntent.getBroadcast(
                context,
                stableRequestCode(listId + task.id),
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
    }

    private fun bindDueBadge(views: RemoteViews, index: Int, task: Task) {
        val badgeId = badgeIds[index]
        val background = when (if (task.isDone) Urgency.NONE else task.urgency()) {
            Urgency.OVERDUE -> {
                R.drawable.bg_notif_badge_overdue
            }

            Urgency.TODAY -> {
                R.drawable.bg_notif_badge_today
            }

            else -> {
                views.setViewVisibility(badgeId, View.GONE)
                return
            }
        }
        views.setViewVisibility(badgeId, View.VISIBLE)
        views.setTextViewText(badgeId, task.dueLabel().orEmpty())
        views.setInt(badgeId, "setBackgroundResource", background)
    }

    private fun bindPagination(context: Context, views: RemoteViews, listId: String, page: Int, totalPages: Int) {
        if (totalPages <= 1) {
            views.setViewVisibility(R.id.paginationBar, View.GONE)
            return
        }
        views.setViewVisibility(R.id.paginationBar, View.VISIBLE)
        views.setTextViewText(
            R.id.tvPageLabel,
            context.getString(R.string.notif_page_of, page + 1, totalPages)
        )

        // INVISIBLE, not GONE, so the remaining button keeps its position between pages.
        val hasPrev = page > 0
        views.setViewVisibility(R.id.btnPrev, if (hasPrev) View.VISIBLE else View.INVISIBLE)
        if (hasPrev) {
            views.setOnClickPendingIntent(
                R.id.btnPrev,
                pagingPendingIntent(
                    context,
                    listId,
                    NotificationActionReceiver.ACTION_PAGE_PREV,
                    "prev"
                )
            )
        }

        val hasNext = page < totalPages - 1
        views.setViewVisibility(R.id.btnNext, if (hasNext) View.VISIBLE else View.INVISIBLE)
        if (hasNext) {
            views.setOnClickPendingIntent(
                R.id.btnNext,
                pagingPendingIntent(
                    context,
                    listId,
                    NotificationActionReceiver.ACTION_PAGE_NEXT,
                    "next"
                )
            )
        }
    }

    private fun pagingPendingIntent(context: Context, listId: String, action: String, suffix: String): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            this.action = action
            putExtra(NotificationActionReceiver.EXTRA_LIST_ID, listId)
        }
        return PendingIntent.getBroadcast(
            context,
            stableRequestCode(listId + suffix),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun stableRequestCode(key: String): Int {
        val h = key.hashCode()
        return if (h == Int.MIN_VALUE) 0 else abs(h)
    }
}
