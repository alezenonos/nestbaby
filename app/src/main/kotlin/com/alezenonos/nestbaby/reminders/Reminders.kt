package com.alezenonos.nestbaby.reminders

import com.alezenonos.nestbaby.logbook.Category
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

/** The reminders a phone can give: time to feed, time for a nappy, and "forgot to log?" for each. */
enum class ReminderKind { FEED, NAPPY, FORGOT_FEED, FORGOT_NAPPY }

/**
 * Hours, from [from] up to but not including [to], in which no reminder rings. They may cross midnight
 * (22:00 to 07:00). The same start and end means no quiet hours at all.
 */
data class QuietHours(
    val from: LocalTime,
    val to: LocalTime,
) {
    /** When a reminder due at [at] rings: at [at], or when the quiet hours it falls in end. */
    fun ringTime(at: LocalDateTime): LocalDateTime {
        val time = at.toLocalTime()
        val inside =
            when {
                from == to -> false
                from < to -> time >= from && time < to
                else -> time >= from || time < to
            }
        return when {
            !inside -> at
            time < to -> at.toLocalDate().atTime(to)
            else -> at.toLocalDate().plusDays(1).atTime(to)
        }
    }
}

/**
 * One phone's reminder choices. Each interval is the parent's own; null means that reminder is off.
 * [forgotAfter] applies to feeds and nappies alike.
 */
data class ReminderSettings(
    val feedAfter: Duration? = null,
    val nappyAfter: Duration? = null,
    val forgotAfter: Duration? = null,
    val quiet: QuietHours? = null,
)

/**
 * A reminder of [kind] that counts from the entry logged at [since] and rings at [at]. [kind] and
 * [since] together name the gap it is about, so it is shown once per gap.
 */
data class Reminder(
    val kind: ReminderKind,
    val since: LocalDateTime,
    val at: LocalDateTime,
)

/**
 * Every reminder [settings] switch on that has not been [shown] yet, soonest first, including any whose
 * time has passed. Feeds of every kind count for feed reminders, nappies for nappy reminders, and
 * health entries for none. While [feedRunning], no feed reminder is given.
 */
fun dueReminders(
    book: Logbook,
    feedRunning: Boolean,
    settings: ReminderSettings,
    shown: Set<Pair<ReminderKind, LocalDateTime>>,
): List<Reminder> {
    val lastFeed = if (feedRunning) null else book.entries.firstOrNull { it.category == Category.FEED }?.at
    val lastNappy = book.entries.firstOrNull { it is Entry.Nappy }?.at
    val candidates =
        listOf(
            Triple(ReminderKind.FEED, lastFeed, settings.feedAfter),
            Triple(ReminderKind.NAPPY, lastNappy, settings.nappyAfter),
            Triple(ReminderKind.FORGOT_FEED, lastFeed, settings.forgotAfter),
            Triple(ReminderKind.FORGOT_NAPPY, lastNappy, settings.forgotAfter),
        )
    return candidates
        .mapNotNull { (kind, since, after) ->
            if (since == null || after == null || (kind to since) in shown) {
                null
            } else {
                val due = since.plus(after)
                Reminder(kind, since, settings.quiet?.ringTime(due) ?: due)
            }
        }.sortedWith(compareBy({ it.at }, { it.kind }))
}

/** The reminder to [show] next, and the reminders it [standsFor], which count as shown with it. */
data class Notification(
    val show: Reminder,
    val standsFor: List<Reminder>,
)

/**
 * What to show next from [due] (soonest first, as [dueReminders] gives it): the soonest reminder. When
 * a feed or nappy reminder and the "forgot to log?" question about the same kind fall at the same time,
 * only the question is shown, because it says more.
 */
fun nextNotification(due: List<Reminder>): Notification? {
    val first = due.firstOrNull() ?: return null
    val forgotFor =
        mapOf(ReminderKind.FEED to ReminderKind.FORGOT_FEED, ReminderKind.NAPPY to ReminderKind.FORGOT_NAPPY)
    val question = due.firstOrNull { it.kind == forgotFor[first.kind] && it.at == first.at }
    return if (question != null) Notification(question, listOf(first)) else Notification(first, emptyList())
}
