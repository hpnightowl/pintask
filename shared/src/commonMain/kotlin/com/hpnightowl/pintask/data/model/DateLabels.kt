package com.hpnightowl.pintask.data.model

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

// Labels shared by the notification (Android RemoteViews) and the Compose screens. The relative
// wording is English, as it always was; dates and weekday names come from the platform's own
// locale-aware formatter because kotlinx-datetime has no localized formatting.

/** A medium-length date in the user's locale, e.g. "Jul 27, 2026". */
internal expect fun formatMediumDate(date: LocalDate): String

/** The weekday's name in the user's locale: short ("Mon") or narrow ("M"). */
internal expect fun weekdayName(day: DayOfWeek, narrow: Boolean): String

fun Task.dueLabel(today: LocalDate = today()): String? {
    val due = dueDate?.toLocalDate() ?: return null
    return when (val days = today.daysUntil(due)) {
        0 -> "Today"
        1 -> "Tomorrow"
        -1 -> "Yesterday"
        in -6..-2 -> "${-days} days ago"
        in 2..6 -> "In $days days"
        else -> formatMediumDate(due)
    }
}

fun Long.toDueDisplay(): String = formatMediumDate(toLocalDate())

private fun DayOfWeek.shortLabel(): String = weekdayName(this, narrow = false)

fun DayOfWeek.initial(): String = weekdayName(this, narrow = true).take(1).uppercase()

/** e.g. "Every day", "Weekdays", "Mon, Wed, Fri"; null when the task does not repeat. */
fun Task.repeatLabel(): String? = when {
    !isRepeating -> null

    repeatMode() == RepeatMode.DAILY -> "Every day"

    else -> when (repeatPresetOf(repeatDays)) {
        RepeatPreset.EVERY_DAY -> "Every day"

        RepeatPreset.WEEKDAYS -> "Weekdays"

        RepeatPreset.WEEKENDS -> "Weekends"

        RepeatPreset.CUSTOM ->
            RepeatDays.ORDER
                .filter { RepeatDays.contains(repeatDays, it) }
                .joinToString(", ") { it.shortLabel() }
    }
}

/** A clock time in the device's short style ("9:05 PM", "21:05"). */
expect fun formatShortTime(time: kotlinx.datetime.LocalTime): String

/** [minuteOfDay] (minutes after midnight) as a short clock time. */
fun formatMinuteOfDay(minuteOfDay: Int): String {
    val m = minuteOfDay.coerceIn(0, 24 * 60 - 1)
    return formatShortTime(kotlinx.datetime.LocalTime(m / 60, m % 60))
}
