package com.alezenonos.nestbaby.reminders

import com.alezenonos.nestbaby.logbook.Logbook
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import java.time.LocalDateTime

/** The phone's alarm for the next reminder: at most one is set at a time. */
interface Alarms {
    /** Sets the alarm for [at], replacing any earlier one; a time in the past rings at once. */
    fun set(at: LocalDateTime)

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
    private val clock: () -> LocalDateTime,
) {
    private val feed = MutableStateFlow(false)

    /** This phone's reminder settings; [update] should run again when they change. */
    val settings: StateFlow<ReminderSettings> get() = prefs.settings

    /** Keeps the parent's new [settings]. */
    fun save(settings: ReminderSettings) = prefs.save(settings)

    /** Records whether a feed is being timed on this phone, for [follow]. */
    fun feedRunning(running: Boolean) {
        feed.value = running
    }

    /**
     * Runs [update] for every change to [books], the settings or a running feed, for as long as it is
     * collected. It runs while the app is open, in the background too, so a feed the other parent logs
     * and this phone syncs moves the alarm.
     */
    suspend fun follow(books: Flow<Logbook>) {
        combine(books, prefs.settings, feed) { book, _, running -> book to running }
            .collect { (book, running) -> update(book, running) }
    }

    /** Works out the reminders due from [book] and sets the alarm for the soonest. */
    fun update(
        book: Logbook,
        feedRunning: Boolean,
    ) {
        prefs.savePending(dueReminders(book, feedRunning, prefs.settings.value, prefs.shown()))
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
        val pending = prefs.pending()
        val next = nextNotification(pending)?.takeIf { !ringTime(it.show.at, now).isAfter(now) }
        if (next != null) {
            val done = next.standsFor + next.show
            done.forEach(prefs::markShown)
            prefs.savePending(pending - done.toSet())
        }
        arm()
        return next?.let { Shown(it.show, reminderText(it.show, now, prefs.lastSynced())) }
    }

    /** Sets the alarm again from what was saved, as after the phone restarts or its clock changes. */
    fun arm() {
        val next = nextNotification(prefs.pending())
        if (next == null) alarms.cancel() else alarms.set(ringTime(next.show.at, clock()))
    }

    /**
     * When a reminder due [at] rings, seen at [now]: a time still ahead was already moved out of quiet
     * hours, but one already past waits for the quiet hours [now] falls in to end.
     */
    private fun ringTime(
        at: LocalDateTime,
        now: LocalDateTime,
    ): LocalDateTime {
        val quiet = prefs.settings.value.quiet
        return if (at.isAfter(now) || quiet == null) at else quiet.ringTime(now)
    }

    /** Forgets every setting and reminder and cancels the alarm, as when the parent signs out. */
    fun clear() {
        prefs.clear()
        alarms.cancel()
    }
}
