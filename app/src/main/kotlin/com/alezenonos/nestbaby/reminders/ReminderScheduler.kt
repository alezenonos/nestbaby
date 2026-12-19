package com.alezenonos.nestbaby.reminders

import com.alezenonos.nestbaby.logbook.Logbook
import kotlinx.coroutines.flow.StateFlow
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
    /** This phone's reminder settings; [update] should run again when they change. */
    val settings: StateFlow<ReminderSettings> get() = prefs.settings

    /** Keeps the parent's new [settings]. */
    fun save(settings: ReminderSettings) = prefs.save(settings)

    /** Works out the reminders due from [book] and sets the alarm for the soonest. */
    fun update(
        book: Logbook,
        feedRunning: Boolean,
    ) {
        prefs.savePending(dueReminders(book, feedRunning, prefs.settings.value, prefs.shown()))
        arm()
    }

    /** Records that the phone finished a sync at [at], for the offline line. */
    fun synced(at: LocalDateTime?) = prefs.saveLastSynced(at)

    /**
     * Shows the reminder whose time has come, if any: marks it (and any it stands for) as shown, sets the
     * alarm for the next one and returns what to show. An alarm that rings early shows nothing.
     */
    fun fired(): Shown? {
        val now = clock()
        val pending = prefs.pending()
        val next = nextNotification(pending)?.takeIf { !it.show.at.isAfter(now) }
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
        if (next == null) alarms.cancel() else alarms.set(next.show.at)
    }

    /** Forgets every setting and reminder and cancels the alarm, as when the parent signs out. */
    fun clear() {
        prefs.clear()
        alarms.cancel()
    }
}
