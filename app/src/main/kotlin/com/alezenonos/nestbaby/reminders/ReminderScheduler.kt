package com.alezenonos.nestbaby.reminders

import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.night.OffTurns
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import java.time.Instant
import java.time.LocalDateTime

/** The phone's alarm for the next reminder: at most one is set at a time. */
interface Alarms {
    /** Sets the alarm for [at], replacing any earlier one; a time in the past rings at once. */
    fun set(at: Instant)

    /** Cancels the alarm, if one is set. */
    fun cancel()
}

/** A reminder that was just shown, and its wording. */
data class Shown(
    val reminder: Reminder,
    val text: ReminderText,
)

/**
 * Keeps this phone's one reminder alarm in step with its entries and settings. [update] is called
 * whenever the entries or the settings change, [fired] when the alarm rings. Everything [fired] needs is
 * saved in [prefs], so it works while the rest of the app is closed.
 */
class ReminderScheduler(
    private val prefs: ReminderPrefs,
    private val alarms: Alarms,
    private val clock: () -> Instant,
) {
    /** This phone's reminder settings; [update] should run again when they change. */
    val settings: StateFlow<ReminderSettings> get() = prefs.settings

    /** Keeps the parent's new [settings]. */
    fun save(settings: ReminderSettings) = prefs.save(settings.copy(off = prefs.settings.value.off))

    /** Keeps when this phone's parent is [off] by the night plan; null without one. */
    fun offTurns(off: OffTurns?) {
        val settings = prefs.settings.value
        prefs.save(settings.copy(off = off?.following(settings.off)))
    }

    /**
     * Runs [update] for every change to [books] or the settings, for as long as it is
     * collected. It runs while the app is open, in the background too, so a feed the other parent logs
     * and this phone syncs moves the alarm.
     */
    suspend fun follow(books: Flow<Logbook>) {
        combine(books, prefs.settings) { book, _ -> book }.collect(::update)
    }

    /** Works out the reminders due from [book] and sets the alarm for the soonest. */
    fun update(book: Logbook) {
        prefs.savePending(dueReminders(book, prefs.settings.value, prefs.shown(), prefs.zone()))
        arm()
    }

    /**
     * Records that the phone finished a sync at [at], for the offline line. Null (the sync engine starting
     * up, before it knows) keeps the time already recorded.
     */
    fun synced(at: LocalDateTime?) {
        if (at != null) prefs.saveLastSynced(at)
    }

    /**
     * Shows the reminder whose time has come, if any: marks it (and any it stands for) as shown, sets the
     * alarm for the next one and returns what to show. An alarm that rings early, or during quiet hours,
     * shows nothing.
     */
    fun fired(): Shown? {
        val now = clock()
        val pending = pending()
        val next = nextNotification(pending)?.takeIf { !ringTime(it.show.at, now).isAfter(now) }
        if (next != null) {
            val done = next.standsFor + next.show
            done.forEach(prefs::markShown)
            prefs.savePending(pending - done.toSet())
        }
        arm()
        return next?.let { Shown(it.show, reminderText(it.show, now, prefs.lastSynced(), prefs.zone())) }
    }

    /** Sets the alarm again from what was saved, as after the phone restarts or its clock changes. */
    fun arm() {
        val next = nextNotification(pending())
        if (next == null) alarms.cancel() else alarms.set(ringTime(next.show.at, clock()))
    }

    /** The saved reminders, timed on the phone's current clock. */
    private fun pending() = retimed(prefs.pending(), prefs.settings.value, prefs.zone())

    /**
     * When a reminder due [at] rings, seen at [now]: never inside quiet hours or the other parent's turn. One
     * already past waits for the quiet hours [now] falls in to end; one ahead is checked again, as a time zone
     * change can move it into them.
     */
    private fun ringTime(
        at: Instant,
        now: Instant,
    ): Instant {
        val rings = prefs.settings.value.ringTime(maxOf(at, now), prefs.zone())
        return if (rings == now) at else rings
    }

    /** Forgets every setting and reminder and cancels the alarm, as when the parent signs out. */
    fun clear() {
        prefs.clear()
        alarms.cancel()
    }
}
