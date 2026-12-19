package com.hpnightowl.pintask.data.model

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import platform.Foundation.NSCalendar
import platform.Foundation.NSDateComponents
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateFormatterMediumStyle
import platform.Foundation.NSDateFormatterNoStyle

internal actual fun formatMediumDate(date: LocalDate): String {
    val components = NSDateComponents().apply {
        year = date.year.toLong()
        month = date.month.number.toLong()
        day = date.day.toLong()
    }
    val nsDate = NSCalendar.currentCalendar.dateFromComponents(components) ?: return date.toString()
    val formatter = NSDateFormatter().apply {
        dateStyle = NSDateFormatterMediumStyle
        timeStyle = NSDateFormatterNoStyle
    }
    return formatter.stringFromDate(nsDate)
}

internal actual fun weekdayName(day: DayOfWeek, narrow: Boolean): String {
    val formatter = NSDateFormatter()
    // Foundation's weekday symbols start on Sunday; ISO numbers Monday as 1 and Sunday as 7.
    val symbols = if (narrow) formatter.veryShortWeekdaySymbols else formatter.shortWeekdaySymbols
    return symbols[day.isoDayNumber % 7] as String
}

actual fun formatShortTime(time: kotlinx.datetime.LocalTime): String {
    val components = NSDateComponents().apply {
        hour = time.hour.toLong()
        minute = time.minute.toLong()
    }
    val nsDate = NSCalendar.currentCalendar.dateFromComponents(components) ?: return time.toString()
    val formatter = NSDateFormatter().apply {
        dateStyle = NSDateFormatterNoStyle
        timeStyle = platform.Foundation.NSDateFormatterShortStyle
    }
    return formatter.stringFromDate(nsDate)
}
