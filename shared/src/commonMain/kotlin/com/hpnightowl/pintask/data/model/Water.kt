package com.hpnightowl.pintask.data.model

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class WaterSettings(
    val goalMl: Int = 2000,
    val glassMl: Int = 250,
    val showOnHome: Boolean = true,
    val remindersOn: Boolean = false,
    /** Active hours for reminders, as minutes after midnight. [dayEndMinute] > [dayStartMinute]. */
    val dayStartMinute: Int = 8 * 60,
    val dayEndMinute: Int = 22 * 60,
    /** Android: show reminders as a full-screen alert when the system allows it. */
    val fullScreen: Boolean = false,
    /** Android: keep today's progress as an ongoing notification. */
    val pinned: Boolean = false,
) {
    companion object {
        const val MIN_GOAL_ML = 500
        const val MAX_GOAL_ML = 6000
        const val GOAL_STEP_ML = 250
        val GLASS_SIZES_ML = listOf(150, 200, 250, 300, 500)

        /** Reminders stay at least this far apart, and never inside a window of this length. */
        const val MIN_ACTIVE_MINUTES = 60
    }
}

@Serializable
data class WaterEntry(val id: String, val atMillis: Long, val ml: Int)

@Serializable
data class WaterData(
    val settings: WaterSettings = WaterSettings(),
    /** Newest last. Only recent days are kept; see [WaterRules.KEEP_DAYS]. */
    @Serializable(with = ImmutableListSerializer::class)
    val entries: ImmutableList<WaterEntry> = persistentListOf(),
    /** No reminder before this time: set by Snooze, and after each reminder so they don't repeat too soon. */
    val quietUntil: Long = 0L,
)

/**
 * Pure rules for the water tracker. Everything takes the current time and zone as parameters so
 * it is testable without a clock.
 *
 * Reminders follow pace, not a timer: the goal is spread evenly across the active hours, and a
 * reminder is due once intake falls half a glass behind that line. Drinking pushes the next one
 * out; reaching the goal stops them for the day.
 */
object WaterRules {
    const val KEEP_DAYS = 35

    /** Nothing within this long after a drink. */
    const val AFTER_DRINK_MILLIS = 45 * 60_000L

    /** While still behind, a reminder repeats after this long. */
    const val REPEAT_MILLIS = 60 * 60_000L

    const val SNOOZE_MILLIS = 30 * 60_000L

    fun dateOf(millis: Long, zone: TimeZone): LocalDate =
        Instant.fromEpochMilliseconds(millis).toLocalDateTime(zone).date

    fun entriesOn(data: WaterData, date: LocalDate, zone: TimeZone): List<WaterEntry> =
        data.entries.filter { dateOf(it.atMillis, zone) == date }

    fun totalOn(data: WaterData, date: LocalDate, zone: TimeZone): Int = entriesOn(data, date, zone).sumOf { it.ml }

    /** How much should be drunk by [minuteOfDay] to finish the goal evenly across the active hours. */
    fun targetBy(settings: WaterSettings, minuteOfDay: Int): Int {
        val start = settings.dayStartMinute
        val end = settings.dayEndMinute
        if (end <= start) return settings.goalMl
        val elapsed = (minuteOfDay - start).coerceIn(0, end - start)
        return (settings.goalMl.toLong() * elapsed / (end - start)).toInt()
    }

    /**
     * When the next reminder is due, or null when reminders are off. A result at or before [now]
     * means "remind now".
     */
    fun nextReminderAt(data: WaterData, now: Long, zone: TimeZone): Long? {
        val settings = data.settings
        if (!settings.remindersOn) return null
        val start = settings.dayStartMinute
        val end = settings.dayEndMinute
        if (end - start < WaterSettings.MIN_ACTIVE_MINUTES || settings.goalMl <= 0) return null

        val lastDrink = data.entries.maxOfOrNull { it.atMillis }
        val today = dateOf(now, zone)
        // Today, then tomorrow (when intake starts again from zero). Two days always settle it.
        for (offset in 0..1) {
            val day = today.plus(DatePeriod(days = offset))
            val total = totalOn(data, day, zone)
            val behindAt = total + settings.glassMl / 2
            if (behindAt >= settings.goalMl) continue

            // First minute at which the pace line passes total + half a glass (ceiling division).
            val span = (end - start).toLong()
            val minute = start + ((behindAt.toLong() * span + settings.goalMl - 1) / settings.goalMl).toInt()
            val dayEnd = at(day, end, zone)
            val candidate = maxOf(
                at(day, minute.coerceAtMost(end), zone),
                at(day, start, zone),
                (lastDrink ?: 0L) + AFTER_DRINK_MILLIS,
                data.quietUntil,
                if (offset == 0) now else 0L,
            )
            if (candidate < dayEnd) return candidate
        }
        return null
    }

    /** True when a reminder should be shown at [now]. */
    fun isDue(data: WaterData, now: Long, zone: TimeZone): Boolean =
        nextReminderAt(data, now, zone)?.let { it <= now } ?: false

    private fun at(day: LocalDate, minuteOfDay: Int, zone: TimeZone): Long {
        val clamped = minuteOfDay.coerceIn(0, 24 * 60 - 1)
        return LocalDateTime(day, LocalTime(clamped / 60, clamped % 60)).toInstant(zone).toEpochMilliseconds()
    }
}
