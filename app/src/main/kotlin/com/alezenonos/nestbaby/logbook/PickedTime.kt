package com.alezenonos.nestbaby.logbook

import java.time.LocalDate
import java.time.LocalDateTime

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

/**
 * [at] moved to [day], as picked on a form's date picker, keeping its time. A time that has not come yet
 * on that day gives [now], so the entry stays on the day picked and out of the future.
 */
fun onDay(
    day: LocalDate,
    at: LocalDateTime,
    now: LocalDateTime,
): LocalDateTime {
    val moved = day.atTime(at.toLocalTime())
    return if (moved.isAfter(now.plusHours(HOURS_AHEAD_ALLOWED))) now else moved
}

/**
 * When the entry happened once [hour]:[minute] is picked: on the day that was [picked], and never in the
 * future ([onDay]); while no day was, on the day the form [opened] on or the night before ([timeOnDay]).
 */
fun pickedTime(
    picked: LocalDate?,
    opened: LocalDate,
    hour: Int,
    minute: Int,
    now: LocalDateTime,
): LocalDateTime {
    if (picked == null) return timeOnDay(opened, hour, minute, now)
    return onDay(picked, picked.atTime(hour, minute), now)
}
