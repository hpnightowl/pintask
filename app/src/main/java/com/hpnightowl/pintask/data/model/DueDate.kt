package com.hpnightowl.pintask.data.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit

enum class Urgency { OVERDUE, TODAY, UPCOMING, NONE }

fun Long.toLocalDate(zone: ZoneId = ZoneOffset.UTC): LocalDate = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()

fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

fun Task.urgency(today: LocalDate = LocalDate.now()): Urgency {
    val due = dueDate?.toLocalDate() ?: return Urgency.NONE
    return when {
        due.isBefore(today) -> Urgency.OVERDUE
        due.isEqual(today) -> Urgency.TODAY
        else -> Urgency.UPCOMING
    }
}

/** Sort weight for "most urgent first". Shared by the task list and the pinned notification. */
fun Urgency.rank(): Int = when (this) {
    Urgency.OVERDUE -> 0
    Urgency.TODAY -> 1
    Urgency.UPCOMING -> 2
    Urgency.NONE -> 3
}

private val dayFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

fun Task.dueLabel(today: LocalDate = LocalDate.now()): String? {
    val due = dueDate?.toLocalDate() ?: return null
    return when (val days = ChronoUnit.DAYS.between(today, due)) {
        0L -> "Today"
        1L -> "Tomorrow"
        -1L -> "Yesterday"
        in -6..-2 -> "${-days} days ago"
        in 2..6 -> "In $days days"
        else -> due.format(dayFormatter)
    }
}

fun Long.toDueDisplay(): String = toLocalDate().format(dayFormatter)
