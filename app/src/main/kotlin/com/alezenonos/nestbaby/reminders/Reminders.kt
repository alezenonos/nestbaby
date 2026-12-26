package com.alezenonos.nestbaby.reminders

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.night.OffTurns
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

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
        return when {
            !time.within(from, to) -> at
            time < to -> at.toLocalDate().atTime(to)
            else -> at.toLocalDate().plusDays(1).atTime(to)
        }
    }
}

/** Whether this time is between [from] and [to], past midnight if need be; never when the two are the same. */
internal fun LocalTime.within(
    from: LocalTime,
    to: LocalTime,
): Boolean =
    when {
        from == to -> false
        from < to -> this >= from && this < to
        else -> this >= from || this < to
    }

/**
 * One phone's reminder choices. Each interval is the parent's own; null means that reminder is off.
 * [forgotAfter] applies to feeds and nappies alike. [off] is when the other parent is up, by the night plan;
 * null without one.
 */
data class ReminderSettings(
    val feedAfter: Duration? = null,
    val nappyAfter: Duration? = null,
    val forgotAfter: Duration? = null,
    val quiet: QuietHours? = null,
    val off: OffTurns? = null,
) {
    /** When a reminder due at [at] rings: never in the quiet hours, nor in the other parent's turn at night. */
    fun ringTime(at: LocalDateTime): LocalDateTime {
        val woken = quiet.held(at)
        return quiet.held(off?.ringTime(woken) ?: woken)
    }

    /** [ringTime] for the moment [at], on the clock of [zone]. */
    fun ringTime(
        at: Instant,
        zone: ZoneId,
    ): Instant {
        val rings = ringTime(LocalDateTime.ofInstant(at, zone))
        // On the night the clocks go back an hour comes twice: a reminder due in the second one stays in it.
        return ZonedDateTime.ofLocal(rings, zone, zone.rules.getOffset(at)).toInstant()
    }
}

private fun QuietHours?.held(at: LocalDateTime) = this?.ringTime(at) ?: at

/**
 * A reminder of [kind] that counts from the entry logged at [since] and rings at [at]. [kind] and
 * [since] together name the gap it is about, so it is shown once per gap. [at] is a moment, not a time on
 * the clock, so an interval is as long as it says on the nights the clocks change.
 */
data class Reminder(
    val kind: ReminderKind,
    val since: LocalDateTime,
    val at: Instant,
)

/**
 * Every reminder [settings] switch on that has not been [shown] yet, soonest first, including any whose
 * time has passed. Feeds of every kind count for feed reminders, nappies for nappy reminders, and
 * health entries for none. A breastfeed being timed, on either phone, counts as a feed from its start, and
 * switching breast goes on with the same feed. Entries show on the clock of [zone].
 */
fun dueReminders(
    book: Logbook,
    settings: ReminderSettings,
    shown: Set<Pair<ReminderKind, LocalDateTime>>,
    zone: ZoneId,
): List<Reminder> {
    val lastFeed = book.entries.firstOrNull(book::isFeed)?.at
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
                Reminder(kind, since, settings.ringTime(since, after, zone))
            }
        }.sortedWith(SOONEST)
}

/** When a reminder [after] the entry at [since] rings. */
private fun ReminderSettings.ringTime(
    since: LocalDateTime,
    after: Duration,
    zone: ZoneId,
): Instant = ringTime(since.atZone(zone).toInstant().plus(after), zone)

private val SOONEST = compareBy<Reminder>({ it.at }, { it.kind })

/**
 * [reminders] with their times worked out again from [settings] on the clock of [zone], where they are now, soonest
 * first; one whose kind is switched off keeps its time. After a time zone change this undoes a hold by
 * quiet hours that applied only on the old clock.
 */
fun retimed(
    reminders: List<Reminder>,
    settings: ReminderSettings,
    zone: ZoneId,
): List<Reminder> =
    reminders
        .map { reminder ->
            val after =
                when (reminder.kind) {
                    ReminderKind.FEED -> settings.feedAfter
                    ReminderKind.NAPPY -> settings.nappyAfter
                    ReminderKind.FORGOT_FEED, ReminderKind.FORGOT_NAPPY -> settings.forgotAfter
                }
            if (after == null) reminder else reminder.copy(at = settings.ringTime(reminder.since, after, zone))
        }.sortedWith(SOONEST)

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
