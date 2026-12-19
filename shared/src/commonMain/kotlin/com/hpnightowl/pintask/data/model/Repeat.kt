package com.hpnightowl.pintask.data.model

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import kotlin.time.Clock

enum class RepeatMode { NONE, DAILY, WEEKLY }

object RepeatDays {
    const val NONE = 0
    const val WEEKDAYS = 0b0011111
    const val WEEKENDS = 0b1100000
    const val EVERY_DAY = 0b1111111

    /** Monday first, matching bit 0. */
    val ORDER: ImmutableList<DayOfWeek> = DayOfWeek.entries.sortedBy { it.isoDayNumber }.toImmutableList()

    fun bitFor(day: DayOfWeek): Int = 1 shl (day.isoDayNumber - 1)

    fun contains(mask: Int, day: DayOfWeek): Boolean = mask and bitFor(day) != 0

    fun toggle(mask: Int, day: DayOfWeek): Int = mask xor bitFor(day)

    fun selectedCount(mask: Int): Int = (mask and EVERY_DAY).countOneBits()
}

fun Task.repeatMode(): RepeatMode = runCatching { RepeatMode.valueOf(repeat) }.getOrDefault(RepeatMode.NONE)

val Task.isRepeating: Boolean
    get() = when (repeatMode()) {
        RepeatMode.NONE -> false
        RepeatMode.DAILY -> true
        RepeatMode.WEEKLY -> RepeatDays.selectedCount(repeatDays) > 0
    }

fun Task.nextOccurrence(after: LocalDate): LocalDate? = when {
    !isRepeating -> null

    repeatMode() == RepeatMode.DAILY -> after.plus(1, DateTimeUnit.DAY)

    else -> (1..7)
        .asSequence()
        .map { after.plus(it, DateTimeUnit.DAY) }
        .firstOrNull { RepeatDays.contains(repeatDays, it.dayOfWeek) }
}

/**
 * Moves a repeating task to its next occurrence instead of retiring it. It stays checked
 * until [rolledOver] re-opens it on that date.
 */
fun Task.completed(today: LocalDate): Task {
    if (!isRepeating) return copy(isDone = true)
    // Advance from today when overdue, so a task missed for a week needs one tap, not seven.
    val from = dueDate?.toLocalDate()?.takeIf { it >= today } ?: today
    val next = nextOccurrence(from) ?: return copy(isDone = true)
    return copy(isDone = true, dueDate = next.toUtcMillis())
}

/** Re-opens a completed repeating task once its next occurrence has arrived. */
fun Task.rolledOver(today: LocalDate): Task {
    if (!isRepeating || !isDone) return this
    val due = dueDate?.toLocalDate() ?: return this
    return if (due > today) this else copy(isDone = false)
}

/** Returns the same instance when nothing changed, so callers can skip the write. */
fun AppData.applyRollover(today: LocalDate = today()): AppData {
    var changed = false
    val updated = lists.map { list ->
        val tasks = list.tasks.map { it.rolledOver(today) }.toImmutableList()
        if (tasks == list.tasks) {
            list
        } else {
            changed = true
            list.copy(tasks = tasks, lastModifiedAt = Clock.System.now().toEpochMilliseconds())
        }
    }
    return if (changed) copy(lists = updated.toImmutableList()) else this
}

/** Which preset a weekly mask matches, so each platform can show its own localized label. */
enum class RepeatPreset { EVERY_DAY, WEEKDAYS, WEEKENDS, CUSTOM }

fun repeatPresetOf(mask: Int): RepeatPreset = when (mask and RepeatDays.EVERY_DAY) {
    RepeatDays.EVERY_DAY -> RepeatPreset.EVERY_DAY
    RepeatDays.WEEKDAYS -> RepeatPreset.WEEKDAYS
    RepeatDays.WEEKENDS -> RepeatPreset.WEEKENDS
    else -> RepeatPreset.CUSTOM
}
