package com.alezenonos.nestbaby.reminders

import com.alezenonos.nestbaby.logbook.gapText
import com.alezenonos.nestbaby.logbook.timeText
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** How long a phone may go without syncing before a reminder warns that an entry may be missing. */
private val SYNC_FRESH = Duration.ofMinutes(30)

/** A reminder notification's [title] and [text]; the text may run to a second line. */
data class ReminderText(
    val title: String,
    val text: String,
)

/**
 * What [reminder] says when it rings at [now]. If the phone has not synced since 30 minutes before
 * [now] ([lastSynced] is null if it never has), a line says the other parent's entry may be missing.
 * Times are on the clock of [zone].
 */
fun reminderText(
    reminder: Reminder,
    now: Instant,
    lastSynced: LocalDateTime?,
    zone: ZoneId,
): ReminderText {
    val ago = gapText(Duration.between(reminder.since, now).toMinutes())
    val time = timeText(LocalDateTime.ofInstant(reminder.since, zone))
    val forgot = "Did you forget to log one? Tap to add it."
    val (title, text) =
        when (reminder.kind) {
            ReminderKind.FEED -> "Last feed $ago ago" to "Started at $time. Tap to log a feed."
            ReminderKind.NAPPY -> "Last nappy $ago ago" to "Changed at $time. Tap to log a nappy."
            ReminderKind.FORGOT_FEED -> "No feed logged since $time" to forgot
            ReminderKind.FORGOT_NAPPY -> "No nappy logged since $time" to forgot
        }
    val caveat =
        when {
            lastSynced == null -> "\nNot synced yet, so an entry from the other parent may not be here yet."
            lastSynced.atZone(zone).toInstant() < now.minus(SYNC_FRESH) ->
                "\nLast synced at ${timeText(lastSynced)}, so an entry from the other parent may not be here yet."
            else -> ""
        }
    return ReminderText(title, text + caveat)
}
