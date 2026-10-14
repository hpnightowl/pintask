package com.hpnightowl.pintask.data.model

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

enum class RepeatMode { NONE, DAILY, WEEKLY }

object RepeatDays {
    const val NONE = 0
    const val WEEKDAYS = 0b0011111
    const val WEEKENDS = 0b1100000
    const val EVERY_DAY = 0b1111111

    val ORDER: ImmutableList<DayOfWeek> = DayOfWeek.entries.toImmutableList()

    fun bitFor(day: DayOfWeek): Int = 1 shl (day.value - 1)

    fun contains(mask: Int, day: DayOfWeek): Boolean = mask and bitFor(day) != 0

    fun toggle(mask: Int, day: DayOfWeek): Int = mask xor bitFor(day)

    fun selectedCount(mask: Int): Int = Integer.bitCount(mask and EVERY_DAY)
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

    repeatMode() == RepeatMode.DAILY -> after.plusDays(1)

    else -> (1..7)
        .asSequence()
        .map { after.plusDays(it.toLong()) }
        .firstOrNull { RepeatDays.contains(repeatDays, it.dayOfWeek) }
}

/**
 * Moves a repeating task to its next occurrence instead of retiring it. It stays checked
 * until [rolledOver] re-opens it on that date.
 */
fun Task.completed(today: LocalDate): Task {
    if (!isRepeating) return copy(isDone = true)
    // Advance from today when overdue, so a task missed for a week needs one tap, not seven.
    val from = dueDate?.toLocalDate()?.takeIf { !it.isBefore(today) } ?: today
    val next = nextOccurrence(from) ?: return copy(isDone = true)
    return copy(isDone = true, dueDate = next.toUtcMillis())
}

/** Re-opens a completed repeating task once its next occurrence has arrived. */
fun Task.rolledOver(today: LocalDate): Task {
    if (!isRepeating || !isDone) return this
    val due = dueDate?.toLocalDate() ?: return this
    return if (due.isAfter(today)) this else copy(isDone = false)
}

/** Returns the same instance when nothing changed, so callers can skip the write. */
fun AppData.applyRollover(today: LocalDate = LocalDate.now()): AppData {
    var changed = false
    val updated = lists.map { list ->
        val tasks = list.tasks.map { it.rolledOver(today) }.toImmutableList()
        if (tasks == list.tasks) {
            list
        } else {
            changed = true
            list.copy(tasks = tasks, lastModifiedAt = System.currentTimeMillis())
        }
    }
    return if (changed) copy(lists = updated.toImmutableList()) else this
}

private fun DayOfWeek.shortLabel(): String = getDisplayName(TextStyle.SHORT, Locale.getDefault())

fun DayOfWeek.initial(): String =
    getDisplayName(TextStyle.NARROW, Locale.getDefault()).take(1).uppercase(Locale.getDefault())

/** e.g. "Every day", "Weekdays", "Mon, Wed, Fri"; null when the task does not repeat. */
fun Task.repeatLabel(): String? = when {
    !isRepeating -> null

    repeatMode() == RepeatMode.DAILY -> "Every day"

    else -> when (repeatDays and RepeatDays.EVERY_DAY) {
        RepeatDays.EVERY_DAY -> {
            "Every day"
        }

        RepeatDays.WEEKDAYS -> {
            "Weekdays"
        }

        RepeatDays.WEEKENDS -> {
            "Weekends"
        }

        else -> {
            RepeatDays.ORDER
                .filter { RepeatDays.contains(repeatDays, it) }
                .joinToString(", ") { it.shortLabel() }
        }
    }
}
