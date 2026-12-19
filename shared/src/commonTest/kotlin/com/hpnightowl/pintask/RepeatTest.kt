package com.hpnightowl.pintask

import com.hpnightowl.pintask.data.model.AppData
import com.hpnightowl.pintask.data.model.RepeatDays
import com.hpnightowl.pintask.data.model.RepeatMode
import com.hpnightowl.pintask.data.model.RepeatPreset
import com.hpnightowl.pintask.data.model.Task
import com.hpnightowl.pintask.data.model.TaskList
import com.hpnightowl.pintask.data.model.applyRollover
import com.hpnightowl.pintask.data.model.completed
import com.hpnightowl.pintask.data.model.isRepeating
import com.hpnightowl.pintask.data.model.nextOccurrence
import com.hpnightowl.pintask.data.model.repeatPresetOf
import com.hpnightowl.pintask.data.model.rolledOver
import com.hpnightowl.pintask.data.model.toLocalDate
import com.hpnightowl.pintask.data.model.toUtcMillis
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class RepeatTest {
    private val monday = LocalDate(2026, 7, 27)

    private fun LocalDate.plusDays(days: Int) = plus(days, DateTimeUnit.DAY)

    private fun LocalDate.minusDays(days: Int) = minus(days, DateTimeUnit.DAY)

    private fun task(
        repeat: RepeatMode = RepeatMode.NONE,
        days: Int = RepeatDays.NONE,
        due: LocalDate? = null,
        done: Boolean = false
    ) = Task(
        id = "t1",
        text = "Water the plants",
        isDone = done,
        repeat = repeat.name,
        repeatDays = days,
        dueDate = due?.toUtcMillis()
    )

    @Test
    fun `non-repeating task has no next occurrence`() {
        assertNull(task().nextOccurrence(monday))
        assertFalse(task().isRepeating)
    }

    @Test
    fun `weekly with no days selected is not repeating`() {
        val t = task(RepeatMode.WEEKLY, RepeatDays.NONE)
        assertFalse(t.isRepeating)
        assertNull(t.nextOccurrence(monday))
    }

    @Test
    fun `daily advances one day`() {
        assertEquals(monday.plusDays(1), task(RepeatMode.DAILY).nextOccurrence(monday))
    }

    @Test
    fun `weekly finds the next selected weekday`() {
        val mwf = RepeatDays.bitFor(DayOfWeek.MONDAY) or
            RepeatDays.bitFor(DayOfWeek.WEDNESDAY) or
            RepeatDays.bitFor(DayOfWeek.FRIDAY)
        val t = task(RepeatMode.WEEKLY, mwf)

        assertEquals(monday.plusDays(2), t.nextOccurrence(monday)) // Mon -> Wed
        assertEquals(monday.plusDays(4), t.nextOccurrence(monday.plusDays(2))) // Wed -> Fri
        assertEquals(monday.plusDays(7), t.nextOccurrence(monday.plusDays(4))) // Fri -> next Mon
    }

    @Test
    fun `weekly on a single day advances a full week`() {
        val t = task(RepeatMode.WEEKLY, RepeatDays.bitFor(DayOfWeek.MONDAY))
        assertEquals(monday.plusDays(7), t.nextOccurrence(monday))
    }

    @Test
    fun `completing a repeating task marks it done and moves the due date`() {
        val t = task(RepeatMode.DAILY, due = monday).completed(monday)
        assertTrue(t.isDone)
        assertEquals(monday.plusDays(1), t.dueDate!!.toLocalDate())
    }

    @Test
    fun `completing an overdue repeating task advances from today, not the stale date`() {
        val staleDue = monday.minusDays(6)
        val t = task(RepeatMode.DAILY, due = staleDue).completed(monday)
        assertEquals(monday.plusDays(1), t.dueDate!!.toLocalDate())
    }

    @Test
    fun `completing a repeating task scheduled ahead keeps its own cadence`() {
        val future = monday.plusDays(3)
        val t = task(RepeatMode.DAILY, due = future).completed(monday)
        assertEquals(future.plusDays(1), t.dueDate!!.toLocalDate())
    }

    @Test
    fun `completing a non-repeating task only marks it done`() {
        val t = task(due = monday).completed(monday)
        assertTrue(t.isDone)
        assertEquals(monday, t.dueDate!!.toLocalDate())
    }

    @Test
    fun `rollover un-checks a repeating task once its occurrence arrives`() {
        val done = task(RepeatMode.DAILY, due = monday, done = true)
        assertFalse(done.rolledOver(monday).isDone)
        assertFalse(done.rolledOver(monday.plusDays(3)).isDone)
    }

    @Test
    fun `rollover leaves a task completed until its next occurrence`() {
        val done = task(RepeatMode.DAILY, due = monday.plusDays(1), done = true)
        assertTrue(done.rolledOver(monday).isDone)
    }

    @Test
    fun `rollover never touches non-repeating or open tasks`() {
        val plain = task(due = monday, done = true)
        assertSame(plain, plain.rolledOver(monday.plusDays(5)))

        val open = task(RepeatMode.DAILY, due = monday)
        assertSame(open, open.rolledOver(monday.plusDays(5)))
    }

    @Test
    fun `complete then rollover is a full cycle`() {
        val start = task(RepeatMode.DAILY, due = monday)

        val completed = start.completed(monday)
        assertTrue(completed.isDone)

        assertTrue(completed.rolledOver(monday).isDone)

        val reopened = completed.rolledOver(monday.plusDays(1))
        assertFalse(reopened.isDone)
        assertEquals(monday.plusDays(1), reopened.dueDate!!.toLocalDate())
    }

    @Test
    fun `applyRollover returns the same instance when nothing changes`() {
        val data =
            AppData(
                lists = persistentListOf(
                    TaskList(id = "l1", name = "Home", tasks = persistentListOf(task()))
                )
            )
        assertSame(data, data.applyRollover(monday.plusDays(30)))
    }

    @Test
    fun `applyRollover resets only the affected lists`() {
        val stale = TaskList(
            id = "l1",
            name = "Daily",
            tasks = persistentListOf(task(RepeatMode.DAILY, due = monday, done = true))
        )
        val untouched =
            TaskList(id = "l2", name = "Other", tasks = persistentListOf(task(done = true)))
        val data = AppData(lists = persistentListOf(stale, untouched))

        val rolled = data.applyRollover(monday.plusDays(1))

        assertFalse(rolled.lists[0].tasks[0].isDone)
        assertSame(untouched, rolled.lists[1])
    }

    @Test
    fun `masks map to their presets`() {
        assertEquals(RepeatPreset.EVERY_DAY, repeatPresetOf(RepeatDays.EVERY_DAY))
        assertEquals(RepeatPreset.WEEKDAYS, repeatPresetOf(RepeatDays.WEEKDAYS))
        assertEquals(RepeatPreset.WEEKENDS, repeatPresetOf(RepeatDays.WEEKENDS))
        assertEquals(RepeatPreset.CUSTOM, repeatPresetOf(RepeatDays.bitFor(DayOfWeek.MONDAY)))
    }

    @Test
    fun `day mask presets cover the expected days`() {
        DayOfWeek.entries.forEach { day ->
            val isWeekend = day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY
            assertEquals(!isWeekend, RepeatDays.contains(RepeatDays.WEEKDAYS, day), day.toString())
            assertEquals(isWeekend, RepeatDays.contains(RepeatDays.WEEKENDS, day), day.toString())
            assertTrue(RepeatDays.contains(RepeatDays.EVERY_DAY, day), day.toString())
        }
        assertEquals(5, RepeatDays.selectedCount(RepeatDays.WEEKDAYS))
        assertEquals(2, RepeatDays.selectedCount(RepeatDays.WEEKENDS))
        assertEquals(7, RepeatDays.selectedCount(RepeatDays.EVERY_DAY))
    }

    @Test
    fun `toggling a day flips only that day`() {
        val mask = RepeatDays.toggle(RepeatDays.WEEKDAYS, DayOfWeek.MONDAY)
        assertFalse(RepeatDays.contains(mask, DayOfWeek.MONDAY))
        assertTrue(RepeatDays.contains(mask, DayOfWeek.TUESDAY))
        assertEquals(RepeatDays.WEEKDAYS, RepeatDays.toggle(mask, DayOfWeek.MONDAY))
    }

    @Test
    fun `an unknown repeat value degrades to non-repeating`() {
        val t = task().copy(repeat = "FORTNIGHTLY")
        assertFalse(t.isRepeating)
    }
}
