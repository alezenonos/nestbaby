package com.alezenonos.nestbaby.reminders

import com.alezenonos.nestbaby.logbook.gapText
import java.time.Duration
import java.time.LocalTime

private const val HALF_HOUR = 30L
private const val FIRST_STEP = 2L
private const val LAST_STEP = 24L

/** The intervals a reminder can be set to: 1 h to 12 h in half hours. */
val INTERVALS: List<Duration> = (FIRST_STEP..LAST_STEP).map { Duration.ofMinutes(it * HALF_HOUR) }

/** The Reminders screen's switches. [notifies] is true for those that ring, which need the permission. */
enum class ReminderSwitch(
    val notifies: Boolean,
) {
    FEED(true),
    NAPPY(true),
    FORGOT(true),
    QUIET(false),
}

private val SHORT_START = Duration.ofHours(3)
private val FORGOT_START = Duration.ofHours(6)
private val QUIET_START = QuietHours(LocalTime.of(22, 0), LocalTime.of(7, 0))

/** Whether [switch] is on in these settings. */
fun ReminderSettings.isOn(switch: ReminderSwitch): Boolean =
    when (switch) {
        ReminderSwitch.FEED -> feedAfter != null
        ReminderSwitch.NAPPY -> nappyAfter != null
        ReminderSwitch.FORGOT -> forgotAfter != null
        ReminderSwitch.QUIET -> quiet != null
    }

/**
 * These settings with [switch] turned [on] or off. Switching on keeps a value already set, or starts
 * where the design says: 3 h for feeds and nappies, 6 h for "forgot", 22:00 to 07:00 for quiet hours.
 */
fun ReminderSettings.turn(
    switch: ReminderSwitch,
    on: Boolean,
): ReminderSettings =
    when (switch) {
        ReminderSwitch.FEED -> copy(feedAfter = if (on) feedAfter ?: SHORT_START else null)
        ReminderSwitch.NAPPY -> copy(nappyAfter = if (on) nappyAfter ?: SHORT_START else null)
        ReminderSwitch.FORGOT -> copy(forgotAfter = if (on) forgotAfter ?: FORGOT_START else null)
        ReminderSwitch.QUIET -> copy(quiet = if (on) quiet ?: QUIET_START else null)
    }

/** The Family tab's line for these settings: "Off", or what is on, as "Feed after 3 h · quiet 22:00 to 07:00". */
fun reminderSummary(settings: ReminderSettings): String {
    val parts =
        listOfNotNull(
            settings.feedAfter?.let { "feed after ${gapText(it.toMinutes())}" },
            settings.nappyAfter?.let { "nappy after ${gapText(it.toMinutes())}" },
            settings.forgotAfter?.let { "forgot after ${gapText(it.toMinutes())}" },
        )
    if (parts.isEmpty()) return "Off"
    val quiet = settings.quiet?.let { "quiet ${it.from} to ${it.to}" }
    return (parts + listOfNotNull(quiet)).joinToString(" · ").replaceFirstChar { it.uppercase() }
}

/** The interval half an hour [up] or down from [from], kept within [INTERVALS]. */
fun stepInterval(
    from: Duration,
    up: Boolean,
): Duration {
    val next = from.plusMinutes(if (up) HALF_HOUR else -HALF_HOUR)
    return next.coerceIn(INTERVALS.first(), INTERVALS.last())
}

/** The time half an hour [up] or down from [from], round the clock. */
fun stepTime(
    from: LocalTime,
    up: Boolean,
): LocalTime = from.plusMinutes(if (up) HALF_HOUR else -HALF_HOUR)
