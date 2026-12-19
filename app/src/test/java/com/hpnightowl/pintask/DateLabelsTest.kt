package com.hpnightowl.pintask

import com.hpnightowl.pintask.data.model.RepeatDays
import com.hpnightowl.pintask.data.model.RepeatMode
import com.hpnightowl.pintask.data.model.Task
import com.hpnightowl.pintask.data.model.dueLabel
import com.hpnightowl.pintask.data.model.repeatLabel
import com.hpnightowl.pintask.data.model.toUtcMillis
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DateLabelsTest {
    private val monday = LocalDate(2026, 7, 27)

    private fun task(repeat: RepeatMode = RepeatMode.NONE, days: Int = RepeatDays.NONE, due: LocalDate? = null) = Task(
        id = "t1",
        text = "Water the plants",
        repeat = repeat.name,
        repeatDays = days,
        dueDate = due?.toUtcMillis()
    )

    @Test
    fun `repeat labels summarise the common presets`() {
        assertEquals("Every day", task(RepeatMode.DAILY).repeatLabel())
        assertEquals("Every day", task(RepeatMode.WEEKLY, RepeatDays.EVERY_DAY).repeatLabel())
        assertEquals("Weekdays", task(RepeatMode.WEEKLY, RepeatDays.WEEKDAYS).repeatLabel())
        assertEquals("Weekends", task(RepeatMode.WEEKLY, RepeatDays.WEEKENDS).repeatLabel())
    }

    @Test
    fun `non-repeating tasks have no repeat label`() {
        assertNull(task(RepeatMode.WEEKLY, RepeatDays.NONE).repeatLabel())
        assertNull(task().copy(repeat = "FORTNIGHTLY").repeatLabel())
    }

    @Test
    fun `due labels are relative near today`() {
        assertEquals("Today", task(due = monday).dueLabel(monday))
        assertEquals("Tomorrow", task(due = monday.plus(1, DateTimeUnit.DAY)).dueLabel(monday))
        assertEquals("In 3 days", task(due = monday.plus(3, DateTimeUnit.DAY)).dueLabel(monday))
        assertEquals("2 days ago", task(due = monday.plus(-2, DateTimeUnit.DAY)).dueLabel(monday))
        assertNull(task().dueLabel(monday))
    }
}
