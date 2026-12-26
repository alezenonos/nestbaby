package com.alezenonos.nestbaby.reminders

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Milk
import com.alezenonos.nestbaby.logbook.NappyKind
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.reminders.ReminderKind.FEED
import com.alezenonos.nestbaby.reminders.ReminderKind.FORGOT_FEED
import com.alezenonos.nestbaby.reminders.ReminderKind.NAPPY
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class ReminderSchedulerTest {
    private val day = LocalDate.of(2026, 12, 19)

    private fun at(
        hour: Int,
        minute: Int = 0,
        on: LocalDate = day,
    ): LocalDateTime = on.atTime(hour, minute)

    /** Records the alarm the scheduler asked for; null when cancelled. */
    private inner class FakeAlarms : Alarms {
        var alarm: LocalDateTime? = null
        var sets = 0

        override fun set(at: Instant) {
            alarm = LocalDateTime.ofInstant(at, zone)
            sets++
        }

        override fun cancel() {
            alarm = null
        }
    }

    private var zone = nicosia
    private var now = at(10)
    private val alarms = FakeAlarms()
    private val store = MemoryKeyValues()
    private val prefs = ReminderPrefs(store) { zone }
    private val scheduler = ReminderScheduler(prefs, alarms) { now.atZone(zone).toInstant() }

    private fun bottle(at: LocalDateTime) = Entry.Bottle(at, "Alex", 120, Milk.FORMULA)

    private fun nappy(at: LocalDateTime) = Entry.Nappy(at, "Sam", NappyKind.WET, rash = false)

    private fun book(vararg entries: Entry) = Logbook(entries.toList())

    @Test
    fun `with every reminder off no alarm is set`() {
        scheduler.update(book(bottle(at(9))))
        assertNull(alarms.alarm)
    }

    @Test
    fun `an entry sets one alarm for the soonest reminder`() {
        prefs.save(ReminderSettings(feedAfter = Duration.ofHours(3), nappyAfter = Duration.ofHours(4)))
        scheduler.update(book(bottle(at(9)), nappy(at(9))))
        assertEquals(at(12), alarms.alarm)
        assertEquals(listOf(reminder(FEED, at(9), at(12)), reminder(NAPPY, at(9), at(13))), prefs.pending())
    }

    @Test
    fun `a newer entry moves the alarm`() {
        prefs.save(ReminderSettings(feedAfter = Duration.ofHours(3)))
        scheduler.update(book(bottle(at(9))))
        scheduler.update(book(bottle(at(9)), bottle(at(11))))
        assertEquals(at(14), alarms.alarm)
    }

    @Test
    fun `switching reminders off cancels the alarm`() {
        prefs.save(ReminderSettings(feedAfter = Duration.ofHours(3)))
        scheduler.update(book(bottle(at(9))))
        prefs.save(ReminderSettings())
        scheduler.update(book(bottle(at(9))))
        assertNull(alarms.alarm)
        assertEquals(emptyList<Reminder>(), prefs.pending())
    }

    @Test
    fun `when the alarm fires the reminder is shown once and the next alarm is set`() {
        prefs.save(ReminderSettings(feedAfter = Duration.ofHours(3), nappyAfter = Duration.ofHours(4)))
        scheduler.update(book(bottle(at(9)), nappy(at(9))))
        now = at(12)
        val shown = scheduler.fired()
        assertEquals(reminder(FEED, at(9), at(12)), shown?.reminder)
        assertEquals("Last feed 3 h ago", shown?.text?.title)
        assertEquals(at(13), alarms.alarm)
        assertEquals(setOf(FEED to at(9)), prefs.shown())
        scheduler.update(book(bottle(at(9)), nappy(at(9))))
        assertEquals(listOf(reminder(NAPPY, at(9), at(13))), prefs.pending())
    }

    @Test
    fun `the alarm still works from what was saved when the app is closed`() {
        prefs.save(ReminderSettings(feedAfter = Duration.ofHours(3)))
        scheduler.update(book(bottle(at(9))))
        now = at(12, 5)
        val reopened = ReminderScheduler(ReminderPrefs(store) { zone }, alarms) { now.atZone(zone).toInstant() }
        assertEquals(reminder(FEED, at(9), at(12)), reopened.fired()?.reminder)
    }

    @Test
    fun `an alarm that fires early shows nothing and is set again`() {
        prefs.save(ReminderSettings(feedAfter = Duration.ofHours(3)))
        scheduler.update(book(bottle(at(9))))
        now = at(11, 58)
        assertNull(scheduler.fired())
        assertEquals(at(12), alarms.alarm)
    }

    @Test
    fun `a merged reminder marks both as shown`() {
        prefs.save(ReminderSettings(feedAfter = Duration.ofHours(1), forgotAfter = Duration.ofHours(2), quiet = night))
        scheduler.update(book(bottle(at(23, 30, day.minusDays(1)))))
        now = at(7)
        assertEquals(FORGOT_FEED, scheduler.fired()?.reminder?.kind)
        val lastFeed = at(23, 30, day.minusDays(1))
        assertEquals(setOf(FEED to lastFeed, FORGOT_FEED to lastFeed), prefs.shown())
        assertNull(alarms.alarm)
    }

    @Test
    fun `the offline line uses the last sync time that was recorded`() {
        prefs.save(ReminderSettings(feedAfter = Duration.ofHours(3)))
        scheduler.synced(at(10))
        scheduler.update(book(bottle(at(9))))
        now = at(12)
        assertEquals(
            "Started at 09:00. Tap to log a feed.\n" +
                "Last synced at 10:00, so an entry from the other parent may not be here yet.",
            scheduler.fired()?.text?.text,
        )
    }

    @Test
    fun `nothing pending means nothing to show`() {
        assertNull(scheduler.fired())
        assertNull(alarms.alarm)
    }

    @Test
    fun `clearing forgets everything and cancels the alarm`() {
        prefs.save(ReminderSettings(feedAfter = Duration.ofHours(3)))
        scheduler.update(book(bottle(at(9))))
        scheduler.clear()
        assertNull(alarms.alarm)
        assertEquals(ReminderSettings(), prefs.settings.value)
        assertEquals(emptyList<Reminder>(), prefs.pending())
    }

    private val night = QuietHours(LocalTime.of(22, 0), LocalTime.of(7, 0))

    @Test
    fun `settings saved through the scheduler are kept and shown to its watchers`() {
        val settings = ReminderSettings(nappyAfter = Duration.ofHours(2))
        scheduler.save(settings)
        assertEquals(settings, scheduler.settings.value)
        assertEquals(settings, ReminderPrefs(store) { zone }.settings.value)
    }

    @Test
    fun `an unknown sync time keeps the last one recorded`() {
        // The sync engine reports no time while it starts up offline; the 10:00 sync still happened.
        scheduler.synced(at(10))
        scheduler.synced(null)
        assertEquals(at(10), prefs.lastSynced())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `following the entries keeps the alarm in step with entries, settings and a running feed`() =
        runTest(UnconfinedTestDispatcher()) {
            val books = MutableStateFlow(book(bottle(at(9))))
            backgroundScope.launch { scheduler.follow(books) }
            assertNull(alarms.alarm)

            scheduler.save(ReminderSettings(feedAfter = Duration.ofHours(3)))
            assertEquals(at(12), alarms.alarm)

            books.value = book(bottle(at(9)), bottle(at(10)))
            assertEquals(at(13), alarms.alarm)

            // A feed being timed, on either phone, counts from its start.
            val timed = Entry.Breastfeed(at(11), "Sam", Side.LEFT, null)
            books.value = book(bottle(at(9)), bottle(at(10)), timed)
            assertEquals(at(14), alarms.alarm)
        }

    @Test
    fun `a reminder already overdue when quiet hours start waits until they end`() {
        // Design: quiet hours hold a reminder until they end. Switched on at 23:00, a feed at 18:00
        // was due at 21:00, before the quiet hours, yet must not ring at 23:00.
        now = at(23)
        prefs.save(ReminderSettings(feedAfter = Duration.ofHours(3), quiet = night))
        scheduler.update(book(bottle(at(18))))
        assertEquals(at(7, on = day.plusDays(1)), alarms.alarm)
        assertNull(scheduler.fired())
        now = at(7, on = day.plusDays(1))
        assertEquals(FEED, scheduler.fired()?.reminder?.kind)
    }

    @Test
    fun `after a time zone change a reminder that now falls in quiet hours waits for them to end`() {
        // A feed at 05:00 Nicosia time with a 3 h reminder rings at 08:00 there. In London (two hours
        // behind in winter) that is 06:00, inside quiet hours that end at 07:00.
        zone = ZoneId.of("Asia/Nicosia")
        val zoned = ReminderPrefs(MemoryKeyValues()) { zone }
        val travelling = ReminderScheduler(zoned, alarms) { now.atZone(zone).toInstant() }
        now = at(6)
        zoned.save(ReminderSettings(feedAfter = Duration.ofHours(3), quiet = night))
        travelling.update(book(bottle(at(5))))
        assertEquals(at(8), alarms.alarm)
        zone = ZoneId.of("Europe/London")
        now = at(4)
        travelling.arm()
        assertEquals(at(7), alarms.alarm)
    }

    @Test
    fun `after a time zone change a reminder held by quiet hours is worked out again on the new clock`() {
        // A feed at 03:00 London time with a 3 h reminder is due at 06:00, held to 07:00 by quiet hours.
        // In Nicosia (two hours ahead in winter) the feed shows at 05:00, so the reminder is due at 08:00,
        // after quiet hours, not at 09:00.
        zone = ZoneId.of("Europe/London")
        val zoned = ReminderPrefs(MemoryKeyValues()) { zone }
        val travelling = ReminderScheduler(zoned, alarms) { now.atZone(zone).toInstant() }
        now = at(4)
        zoned.save(ReminderSettings(feedAfter = Duration.ofHours(3), quiet = night))
        travelling.update(book(bottle(at(3))))
        assertEquals(at(7), alarms.alarm)
        zone = ZoneId.of("Asia/Nicosia")
        now = at(6)
        travelling.arm()
        assertEquals(at(8), alarms.alarm)
    }
}
