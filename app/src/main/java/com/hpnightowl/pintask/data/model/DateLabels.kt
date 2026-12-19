package com.hpnightowl.pintask.data.model

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toJavaDayOfWeek
import kotlinx.datetime.toJavaLocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

// Locale-aware labels for the shared model. kotlinx-datetime has no localized formatting, so
// these stay on the Android side and go through java.time.

private val dayFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

fun Task.dueLabel(today: LocalDate = today()): String? {
    val due = dueDate?.toLocalDate() ?: return null
    return when (val days = today.daysUntil(due)) {
        0 -> "Today"
        1 -> "Tomorrow"
        -1 -> "Yesterday"
        in -6..-2 -> "${-days} days ago"
        in 2..6 -> "In $days days"
        else -> due.toJavaLocalDate().format(dayFormatter)
    }
}

fun Long.toDueDisplay(): String = toLocalDate().toJavaLocalDate().format(dayFormatter)

private fun DayOfWeek.shortLabel(): String = toJavaDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.getDefault())

fun DayOfWeek.initial(): String = toJavaDayOfWeek()
    .getDisplayName(TextStyle.NARROW, Locale.getDefault())
    .take(1)
    .uppercase(Locale.getDefault())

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
