package com.alezenonos.nestbaby.logbook

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private const val MINUTES_PER_HOUR = 60
private const val SECONDS_PER_MINUTE = 60
private const val DAYS_PER_WEEK = 7
private val DATE = DateTimeFormatter.ofPattern("dd-MM-yyyy")
private val TIME = DateTimeFormatter.ofPattern("HH:mm")

/** A gap since the last entry, as "5 min", "2 h" or "1 h 10 min". */
fun gapText(minutes: Long): String {
    val hours = minutes / MINUTES_PER_HOUR
    val rest = minutes % MINUTES_PER_HOUR
    return when {
        hours == 0L -> "$rest min"
        rest == 0L -> "$hours h"
        else -> "$hours h $rest min"
    }
}

/** A running timer as "m:ss", or "h:mm:ss" past an hour. */
fun timerText(seconds: Long): String {
    val s = seconds % SECONDS_PER_MINUTE
    val totalMinutes = seconds / SECONDS_PER_MINUTE
    val m = totalMinutes % MINUTES_PER_HOUR
    val h = totalMinutes / MINUTES_PER_HOUR
    return if (h > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.ROOT, "%d:%02d", totalMinutes, s)
    }
}

/** A date as the app shows it: day first, "18-12-2026". */
fun dateText(date: LocalDate): String = date.format(DATE)

/** A time on the 24-hour clock, "09:05". */
fun timeText(at: LocalDateTime): String = at.format(TIME)

/** When a form's entry happened: "Today, 14:05", or "17-12-2026, 09:30" on another day. */
fun whenText(
    at: LocalDateTime,
    today: LocalDate,
): String {
    val day = if (at.toLocalDate() == today) "Today" else dateText(at.toLocalDate())
    return "$day, ${timeText(at)}"
}

/** The baby's age: days in the first week, whole weeks after. */
fun ageText(
    born: LocalDate,
    today: LocalDate,
): String {
    val days = ChronoUnit.DAYS.between(born, today)
    val weeks = days / DAYS_PER_WEEK
    return when {
        weeks == 0L -> plural(days, "day") + " old"
        else -> plural(weeks, "week") + " old"
    }
}

private fun plural(
    count: Long,
    unit: String,
) = if (count == 1L) "1 $unit" else "$count ${unit}s"

private const val HOURS_AHEAD_ALLOWED = 1L

/**
 * [hour]:[minute] on [day], as picked on a form's time picker. A time more than an hour after
 * [now] cannot have happened yet, so it is taken as the day before: at 00:10, "23:50" is last night.
 * [day] is the day the form opened on, not the last time picked, so a correction can come back to it.
 */
fun timeOnDay(
    day: LocalDate,
    hour: Int,
    minute: Int,
    now: LocalDateTime,
): LocalDateTime {
    val picked = day.atTime(hour, minute)
    return if (picked.isAfter(now.plusHours(HOURS_AHEAD_ALLOWED))) picked.minusDays(1) else picked
}
