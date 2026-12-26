package com.alezenonos.nestbaby.reminders

import com.alezenonos.nestbaby.logbook.DoseUnit
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Milk
import com.alezenonos.nestbaby.logbook.NappyKind
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.night.OffTime
import com.alezenonos.nestbaby.night.OffTurns
import com.alezenonos.nestbaby.reminders.ReminderKind.FEED
import com.alezenonos.nestbaby.reminders.ReminderKind.FORGOT_FEED
import com.alezenonos.nestbaby.reminders.ReminderKind.FORGOT_NAPPY
import com.alezenonos.nestbaby.reminders.ReminderKind.NAPPY
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class RemindersTest {
    private val today = LocalDate.of(2026, 12, 19)
    private val tomorrow = today.plusDays(1)

    private fun at(
        hour: Int,
        minute: Int = 0,
        day: LocalDate = today,
    ): LocalDateTime = day.atTime(hour, minute)

    private fun hours(h: Long) = Duration.ofHours(h)

    private fun bottle(at: LocalDateTime) = Entry.Bottle(at, "Alex", 120, Milk.FORMULA)

    private fun breastfeed(at: LocalDateTime) = Entry.Breastfeed(at, "Sam", Side.LEFT, 15)

    private fun solids(at: LocalDateTime) = Entry.Solids(at, "Alex", "Carrot", 30)

    private fun nappy(at: LocalDateTime) = Entry.Nappy(at, "Sam", NappyKind.WET, rash = false)

    private val night = QuietHours(LocalTime.of(22, 0), LocalTime.of(7, 0))

    private fun due(
        vararg entries: Entry,
        settings: ReminderSettings,
        shown: Set<Pair<ReminderKind, Instant>> = emptySet(),
    ) = dueReminders(bookOf(entries.toList()), settings, shown, nicosia)

    @Test
    fun `a feed reminder rings the set hours after the latest feed started`() {
        assertEquals(
            listOf(reminder(FEED, at(9, 15), at(12, 15))),
            due(bottle(at(9, 15)), settings = ReminderSettings(feedAfter = hours(3))),
        )
    }

    @Test
    fun `breastfeeds and solids count as feeds and the latest one wins`() {
        val settings = ReminderSettings(feedAfter = hours(3))
        assertEquals(listOf(reminder(FEED, at(8), at(11))), due(breastfeed(at(8)), settings = settings))
        assertEquals(listOf(reminder(FEED, at(8), at(11))), due(solids(at(8)), settings = settings))
        assertEquals(
            listOf(reminder(FEED, at(10), at(13))),
            due(bottle(at(7)), solids(at(10)), breastfeed(at(8)), settings = settings),
        )
    }

    // Issue 140: Today counts the feed from its first side, so its reminder does too.
    @Test
    fun `switching breast goes on with the same feed`() {
        val left = Entry.Breastfeed(at(9), "You", Side.LEFT, 20, ended = at(9, 20))
        val right = Entry.Breastfeed(at(9, 20), "You", Side.RIGHT, null)
        val settings = ReminderSettings(feedAfter = hours(3))
        assertEquals(listOf(reminder(FEED, at(9), at(12))), due(left, right, settings = settings))
    }

    @Test
    fun `a nappy reminder rings the set hours after the latest nappy`() {
        assertEquals(
            listOf(reminder(NAPPY, at(8, 30), at(11, 30))),
            due(nappy(at(6)), nappy(at(8, 30)), bottle(at(9)), settings = ReminderSettings(nappyAfter = hours(3))),
        )
    }

    @Test
    fun `forgot to log asks about feeds and nappies separately`() {
        assertEquals(
            listOf(reminder(FORGOT_NAPPY, at(8, 30), at(14, 30)), reminder(FORGOT_FEED, at(9, 15), at(15, 15))),
            due(bottle(at(9, 15)), nappy(at(8, 30)), settings = ReminderSettings(forgotAfter = hours(6))),
        )
    }

    @Test
    fun `health entries never count`() {
        val settings = ReminderSettings(feedAfter = hours(3), nappyAfter = hours(3), forgotAfter = hours(6))
        val book =
            due(
                bottle(at(9)),
                nappy(at(9)),
                Entry.Temperature(at(11), "Alex", 378),
                Entry.Medicine(at(12), "Sam", "Paracetamol", "2.5", DoseUnit.ML),
                settings = settings,
            )
        assertEquals(
            listOf(
                reminder(FEED, at(9), at(12)),
                reminder(NAPPY, at(9), at(12)),
                reminder(FORGOT_FEED, at(9), at(15)),
                reminder(FORGOT_NAPPY, at(9), at(15)),
            ),
            book,
        )
    }

    @Test
    fun `nothing is due when every reminder is off`() {
        assertEquals(emptyList<Reminder>(), due(bottle(at(9)), nappy(at(9)), settings = ReminderSettings()))
    }

    @Test
    fun `a reminder needs an entry of its kind to count from`() {
        val settings = ReminderSettings(feedAfter = hours(3), nappyAfter = hours(3), forgotAfter = hours(6))
        assertEquals(emptyList<Reminder>(), due(settings = settings))
        assertEquals(
            listOf(reminder(NAPPY, at(9), at(12)), reminder(FORGOT_NAPPY, at(9), at(15))),
            due(nappy(at(9)), settings = settings),
        )
    }

    @Test
    fun `a breastfeed being timed counts as the latest feed from its start, so a forgotten timer still reminds`() {
        val settings = ReminderSettings(feedAfter = hours(3), nappyAfter = hours(3), forgotAfter = hours(6))
        val timedBySam = Entry.Breastfeed(at(10), "Sam", Side.LEFT, null)
        assertEquals(
            listOf(
                reminder(NAPPY, at(9), at(12)),
                reminder(FEED, at(10), at(13)),
                reminder(FORGOT_NAPPY, at(9), at(15)),
                reminder(FORGOT_FEED, at(10), at(16)),
            ),
            due(bottle(at(8)), nappy(at(9)), timedBySam, settings = settings),
        )
    }

    @Test
    fun `a reminder already shown is not due again until a newer entry`() {
        val settings = ReminderSettings(feedAfter = hours(3))
        val shown = setOf(FEED to at(9, 15).on())
        assertEquals(emptyList<Reminder>(), due(bottle(at(9, 15)), settings = settings, shown = shown))
        assertEquals(
            listOf(reminder(FEED, at(11), at(14))),
            due(bottle(at(9, 15)), bottle(at(11)), settings = settings, shown = shown),
        )
    }

    @Test
    fun `a shown reminder of one kind does not hide another kind from the same entry`() {
        val settings = ReminderSettings(feedAfter = hours(3), forgotAfter = hours(6))
        assertEquals(
            listOf(reminder(FORGOT_FEED, at(9), at(15))),
            due(bottle(at(9)), settings = settings, shown = setOf(FEED to at(9).on())),
        )
    }

    @Test
    fun `a reminder whose time has passed is still due`() {
        val yesterday = today.minusDays(1)
        assertEquals(
            listOf(reminder(FEED, at(9, day = yesterday), at(12, day = yesterday))),
            due(bottle(at(9, day = yesterday)), settings = ReminderSettings(feedAfter = hours(3))),
        )
    }

    @Test
    fun `reminders come soonest first`() {
        val settings = ReminderSettings(feedAfter = hours(5), nappyAfter = hours(1))
        assertEquals(
            listOf(FEED, NAPPY),
            due(bottle(at(6)), nappy(at(12)), settings = settings).map { it.kind },
        )
        assertEquals(
            listOf(NAPPY, FEED),
            due(bottle(at(9)), nappy(at(9)), settings = settings).map { it.kind },
        )
    }

    @Test
    fun `quiet hours move a reminder to when they end`() {
        val settings = ReminderSettings(feedAfter = hours(3), quiet = night)
        val morning = at(7, day = tomorrow)
        assertEquals(listOf(reminder(FEED, at(21, 30), morning)), due(bottle(at(21, 30)), settings = settings))
        assertEquals(listOf(reminder(FEED, at(19, 30), morning)), due(bottle(at(19, 30)), settings = settings))
    }

    @Test
    fun `a reminder after midnight inside quiet hours waits until the same morning`() {
        val settings = ReminderSettings(feedAfter = hours(1), quiet = night)
        assertEquals(listOf(reminder(FEED, at(3), at(7))), due(bottle(at(3)), settings = settings))
    }

    @Test
    fun `quiet hours across midnight leave reminders outside them alone`() {
        assertEquals(at(7), night.ringTime(at(7)))
        assertEquals(at(21, 59), night.ringTime(at(21, 59)))
        assertEquals(at(7, day = tomorrow), night.ringTime(at(22)))
        assertEquals(at(7), night.ringTime(at(6, 59)))
    }

    @Test
    fun `daytime quiet hours hold back only what falls inside them`() {
        val nap = QuietHours(LocalTime.of(13, 0), LocalTime.of(15, 0))
        assertEquals(at(15), nap.ringTime(at(14)))
        assertEquals(at(15), nap.ringTime(at(13)))
        assertEquals(at(12, 59), nap.ringTime(at(12, 59)))
        assertEquals(at(15), nap.ringTime(at(15)))
        assertEquals(at(16), nap.ringTime(at(16)))
    }

    @Test
    fun `quiet hours that start and end at the same time hold nothing back`() {
        val none = QuietHours(LocalTime.of(22, 0), LocalTime.of(22, 0))
        assertEquals(at(22), none.ringTime(at(22)))
        assertEquals(at(3), none.ringTime(at(3)))
    }

    // Issue 141. In Cyprus the clocks go from 03:00 to 04:00 on 28 March 2027, and from 04:00 back to 03:00
    // on 31 October 2027.
    @Test
    fun `an interval is as long as it says on the nights the clocks change`() {
        val spring = LocalDate.of(2027, 3, 28)
        val autumn = LocalDate.of(2027, 10, 31)
        val settings = ReminderSettings(feedAfter = hours(3))
        val ringsAt = { since: LocalDateTime -> due(bottle(since), settings = settings).single().at }
        // 02:00 is 00:00 UTC, three hours later 03:00 UTC, when clocks say 06:00.
        assertEquals(Instant.parse("2027-03-28T03:00:00Z"), ringsAt(spring.atTime(2, 0)))
        // 01:30 is 22:30 UTC the day before, three hours later 01:30 UTC: 03:30 for the second time.
        assertEquals(Instant.parse("2027-10-31T01:30:00Z"), ringsAt(autumn.atTime(1, 30)))
    }

    // Issue 189: the clocks go from 04:00 back to 03:00 on 25 October 2026, at 01:00 UTC.
    @Test
    fun `an interval counts from the second of two equal clock times when the feed was then`() {
        val feed = bottle(LocalDateTime.of(2026, 10, 25, 3, 30))
        val second = Instant.parse("2026-10-25T01:30:00Z")
        val book = Logbook(listOf(feed), mapOf(feed.id to second))
        val reminder = dueReminders(book, ReminderSettings(feedAfter = hours(3)), emptySet(), nicosia).single()
        assertEquals(Reminder(FEED, second, Instant.parse("2026-10-25T04:30:00Z")), reminder)
    }

    @Test
    fun `quiet hours end on the clock on the nights the clocks change`() {
        val settings = ReminderSettings(feedAfter = hours(3), quiet = night)
        val evening = LocalDate.of(2027, 10, 30).atTime(23, 0)
        // 07:00 on 31 October is 05:00 UTC, the clocks having gone back.
        val rings = due(bottle(evening), settings = settings).single().at
        assertEquals(Instant.parse("2027-10-31T05:00:00Z"), rings)
    }

    @Test
    fun `quiet hours that end in the hour that comes twice never bring a reminder forward`() {
        val quiet = QuietHours(LocalTime.of(2, 0), LocalTime.of(3, 30))
        val settings = ReminderSettings(feedAfter = hours(3), quiet = quiet)
        // 01:15 is 22:15 UTC the day before, three hours later 01:15 UTC: 03:15 for the second time. The
        // quiet hours then end at the second 03:30, which is 01:30 UTC.
        val rings = due(bottle(LocalDate.of(2027, 10, 31).atTime(1, 15)), settings = settings).single().at
        assertEquals(Instant.parse("2027-10-31T01:30:00Z"), rings)
    }

    /** The night plan: off until 03:00, a time that comes twice on 31 October 2027. */
    @Test
    fun `the other parent's turn holds a reminder on the nights the clocks change`() {
        val off = OffTurns(OffTime(LocalTime.of(22, 0), LocalTime.of(3, 0)))
        val settings = ReminderSettings(feedAfter = hours(3), off = off)
        val ringsAt = { since: LocalDateTime -> due(bottle(since), settings = settings).single().at }
        val autumn = LocalDate.of(2027, 10, 31)
        // Due at 23:00 and at 02:30, held until 07:00: 05:00 UTC once the clocks have gone back.
        assertEquals(Instant.parse("2027-10-31T05:00:00Z"), ringsAt(LocalDate.of(2027, 10, 30).atTime(20, 0)))
        assertEquals(Instant.parse("2027-10-31T05:00:00Z"), ringsAt(LocalDate.of(2027, 10, 30).atTime(23, 30)))
        // 01:30 is 22:30 UTC, three hours later 01:30 UTC: 03:30 for the second time, in this parent's own turn.
        assertEquals(Instant.parse("2027-10-31T01:30:00Z"), ringsAt(autumn.atTime(1, 30)))
        // 07:00 on 28 March is 04:00 UTC, the clocks having gone forward.
        assertEquals(Instant.parse("2027-03-28T04:00:00Z"), ringsAt(LocalDate.of(2027, 3, 27).atTime(23, 0)))
    }
}
