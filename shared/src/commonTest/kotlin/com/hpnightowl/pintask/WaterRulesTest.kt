package com.hpnightowl.pintask

import com.hpnightowl.pintask.data.model.WaterData
import com.hpnightowl.pintask.data.model.WaterEntry
import com.hpnightowl.pintask.data.model.WaterRules
import com.hpnightowl.pintask.data.model.WaterSettings
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Goal 2000 ml over 8:00–22:00 (840 min), 250 ml glasses: half a glass behind with nothing
// drunk is 125 ml, which the pace line reaches at 8:00 + ceil(125 * 840 / 2000) min = 8:53.
class WaterRulesTest {
    private val zone = TimeZone.UTC
    private val day = LocalDate(2026, 12, 19)
    private val nextDay = LocalDate(2026, 12, 20)
    private val on = WaterSettings(remindersOn = true)

    private fun at(hour: Int, minute: Int = 0, date: LocalDate = day): Long =
        LocalDateTime(date.year, date.month, date.day, hour, minute).toInstant(zone).toEpochMilliseconds()

    private fun data(vararg drinks: Pair<Long, Int>, settings: WaterSettings = on, quietUntil: Long = 0L) = WaterData(
        settings = settings,
        entries = drinks.mapIndexed { i, (time, ml) -> WaterEntry("e$i", time, ml) }.toImmutableList(),
        quietUntil = quietUntil,
    )

    @Test
    fun noRemindersWhenTurnedOff() {
        assertNull(WaterRules.nextReminderAt(data(settings = WaterSettings()), at(12), zone))
    }

    @Test
    fun firstReminderWaitsUntilHalfAGlassBehind() {
        assertEquals(at(8, 53), WaterRules.nextReminderAt(data(), at(7), zone))
    }

    @Test
    fun remindsNowWhenAlreadyBehind() {
        val water = data()
        assertEquals(at(12), WaterRules.nextReminderAt(water, at(12), zone))
        assertTrue(WaterRules.isDue(water, at(12), zone))
    }

    @Test
    fun drinkingAheadOfPacePushesTheReminderOut() {
        // 1000 ml by 11:50 → behind at 1125 ml, reached at 8:00 + ceil(1125 * 840 / 2000) = 15:53.
        val water = data(at(11, 50) to 1000)
        assertEquals(at(15, 53), WaterRules.nextReminderAt(water, at(12), zone))
        assertFalse(WaterRules.isDue(water, at(12), zone))
    }

    @Test
    fun stillBehindAfterADrinkWaitsTheAfterDrinkGap() {
        // 250 ml is still behind at noon, but nothing comes within 45 minutes of the drink.
        assertEquals(at(12, 35), WaterRules.nextReminderAt(data(at(11, 50) to 250), at(12), zone))
    }

    @Test
    fun snoozeHoldsRemindersOff() {
        assertEquals(at(13), WaterRules.nextReminderAt(data(quietUntil = at(13)), at(12), zone))
    }

    @Test
    fun goalReachedMovesToTomorrow() {
        val water = data(at(9) to 1000, at(13) to 1000)
        assertEquals(at(8, 53, nextDay), WaterRules.nextReminderAt(water, at(14), zone))
    }

    @Test
    fun afterActiveHoursMovesToTomorrow() {
        assertEquals(at(8, 53, nextDay), WaterRules.nextReminderAt(data(), at(22, 30), zone))
    }

    @Test
    fun yesterdaysDrinksDoNotCountToday() {
        val water = data(at(20, date = LocalDate(2026, 12, 18)) to 2000, at(9) to 250)
        assertEquals(250, WaterRules.totalOn(water, day, zone))
        assertEquals(1, WaterRules.entriesOn(water, day, zone).size)
    }

    @Test
    fun targetFollowsThePaceLine() {
        assertEquals(0, WaterRules.targetBy(on, 7 * 60))
        assertEquals(1000, WaterRules.targetBy(on, 15 * 60))
        assertEquals(2000, WaterRules.targetBy(on, 23 * 60))
    }

    @Test
    fun tooShortActiveHoursDisableReminders() {
        val settings = on.copy(dayStartMinute = 12 * 60, dayEndMinute = 12 * 60 + 30)
        assertNull(WaterRules.nextReminderAt(data(settings = settings), at(12, 10), zone))
    }
}
