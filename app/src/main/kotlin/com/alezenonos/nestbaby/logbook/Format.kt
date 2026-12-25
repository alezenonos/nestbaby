package com.alezenonos.nestbaby.logbook

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private const val MINUTES_PER_HOUR = 60
private const val SECONDS_PER_MINUTE = 60
internal const val DAYS_PER_WEEK = 7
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

/** A day as a parent says it: "Today", "Yesterday", or its date. */
fun dayText(
    day: LocalDate,
    today: LocalDate,
): String =
    when (day) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> dateText(day)
    }

/** How long ago the [last] feed was, "Last 40 min ago"; its date when it was before yesterday. */
fun lastFeedText(
    last: LocalDateTime?,
    now: LocalDateTime,
): String =
    when {
        last == null -> "None yet"
        last.toLocalDate() < now.toLocalDate().minusDays(1) -> "Last on ${dateText(last.toLocalDate())}"
        else -> "Last ${gapText(Duration.between(last, now).toMinutes().coerceAtLeast(0))} ago"
    }

/** Why [at] cannot be when something happened to the baby [born] then; null when it can. */
fun beforeBirth(
    at: LocalDateTime,
    born: LocalDate,
): String? = "This is before the birth date, ${dateText(born)}.".takeIf { at.toLocalDate() < born }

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

internal fun plural(
    count: Long,
    unit: String,
) = if (count == 1L) "1 $unit" else "$count ${unit}s"
