package com.hpnightowl.pintask.data.model

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toJavaDayOfWeek
import kotlinx.datetime.toJavaLocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

private val dayFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

internal actual fun formatMediumDate(date: LocalDate): String = date.toJavaLocalDate().format(dayFormatter)

internal actual fun weekdayName(day: DayOfWeek, narrow: Boolean): String = day.toJavaDayOfWeek()
    .getDisplayName(if (narrow) TextStyle.NARROW else TextStyle.SHORT, Locale.getDefault())

private val timeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

actual fun formatShortTime(time: kotlinx.datetime.LocalTime): String =
    java.time.LocalTime.of(time.hour, time.minute).format(timeFormatter)
