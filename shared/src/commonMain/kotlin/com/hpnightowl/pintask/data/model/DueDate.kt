package com.hpnightowl.pintask.data.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.Instant

enum class Urgency { OVERDUE, TODAY, UPCOMING, NONE }

/** The current date in the device's time zone. The single "now" the rules below default to. */
fun today(zone: TimeZone = TimeZoneContext.System.currentTimeZone()): LocalDate = Clock.System.todayIn(zone)

/** Due dates are stored as UTC-midnight epoch millis, so UTC is the default zone here. */
fun Long.toLocalDate(zone: TimeZone = TimeZone.UTC): LocalDate =
    Instant.fromEpochMilliseconds(this).toLocalDateTime(zone).date

fun LocalDate.toUtcMillis(): Long = atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()

fun Task.urgency(today: LocalDate = today()): Urgency {
    val due = dueDate?.toLocalDate() ?: return Urgency.NONE
    return when {
        due < today -> Urgency.OVERDUE
        due == today -> Urgency.TODAY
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
