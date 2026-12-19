package com.alezenonos.nestbaby.reminders

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalTime

class ReminderChoicesTest {
    private fun hours(h: Double) = Duration.ofMinutes((h * 60).toLong())

    @Test
    fun `intervals run from 1 h to 12 h in half hours`() {
        // Design: "Intervals go from 1 h to 12 h in half hours."
        assertEquals(23, INTERVALS.size)
        assertEquals(hours(1.0), INTERVALS.first())
        assertEquals(hours(1.5), INTERVALS[1])
        assertEquals(hours(12.0), INTERVALS.last())
    }

    @Test
    fun `switching on starts at the design's values`() {
        // Design: feed 3 h, nappy 3 h, forgot 6 h, quiet 22:00 to 07:00.
        val on =
            ReminderSwitch.entries.fold(ReminderSettings()) { settings, switch -> settings.turn(switch, on = true) }
        val quiet = QuietHours(LocalTime.of(22, 0), LocalTime.of(7, 0))
        assertEquals(ReminderSettings(hours(3.0), hours(3.0), hours(6.0), quiet), on)
    }

    @Test
    fun `switching off clears only that setting`() {
        val all = ReminderSwitch.entries.fold(ReminderSettings()) { s, switch -> s.turn(switch, on = true) }
        assertNull(all.turn(ReminderSwitch.FEED, on = false).feedAfter)
        assertEquals(all.nappyAfter, all.turn(ReminderSwitch.FEED, on = false).nappyAfter)
        assertNull(all.turn(ReminderSwitch.NAPPY, on = false).nappyAfter)
        assertNull(all.turn(ReminderSwitch.FORGOT, on = false).forgotAfter)
        assertNull(all.turn(ReminderSwitch.QUIET, on = false).quiet)
        assertEquals(all.quiet, all.turn(ReminderSwitch.FORGOT, on = false).quiet)
    }

    @Test
    fun `switching on again keeps a chosen interval`() {
        val chosen = ReminderSettings(feedAfter = hours(4.5))
        assertEquals(hours(4.5), chosen.turn(ReminderSwitch.FEED, on = true).feedAfter)
    }

    @Test
    fun `a switch is on while its setting is set`() {
        val settings = ReminderSettings(nappyAfter = hours(2.0))
        assertTrue(settings.isOn(ReminderSwitch.NAPPY))
        assertFalse(settings.isOn(ReminderSwitch.FEED))
        assertFalse(settings.isOn(ReminderSwitch.FORGOT))
        assertFalse(settings.isOn(ReminderSwitch.QUIET))
        assertTrue(ReminderSettings(forgotAfter = hours(6.0)).isOn(ReminderSwitch.FORGOT))
        assertTrue(ReminderSettings(feedAfter = hours(6.0)).isOn(ReminderSwitch.FEED))
    }

    @Test
    fun `only the three reminders need the notification permission`() {
        assertTrue(ReminderSwitch.FEED.notifies)
        assertTrue(ReminderSwitch.NAPPY.notifies)
        assertTrue(ReminderSwitch.FORGOT.notifies)
        assertFalse(ReminderSwitch.QUIET.notifies)
    }

    @Test
    fun `the summary names what is on`() {
        assertEquals("Off", reminderSummary(ReminderSettings()))
        val quiet = QuietHours(LocalTime.of(22, 0), LocalTime.of(7, 0))
        assertEquals(
            "Feed after 3 h · nappy after 2 h 30 min · forgot after 6 h · quiet 22:00 to 07:00",
            reminderSummary(ReminderSettings(hours(3.0), hours(2.5), hours(6.0), quiet)),
        )
        assertEquals("Nappy after 1 h", reminderSummary(ReminderSettings(nappyAfter = hours(1.0))))
        // Quiet hours alone ring nothing.
        assertEquals("Off", reminderSummary(ReminderSettings(quiet = quiet)))
    }

    @Test
    fun `an interval steps by half an hour and stops at 1 h and 12 h`() {
        assertEquals(hours(3.5), stepInterval(hours(3.0), up = true))
        assertEquals(hours(2.5), stepInterval(hours(3.0), up = false))
        assertEquals(hours(1.0), stepInterval(hours(1.0), up = false))
        assertEquals(hours(12.0), stepInterval(hours(12.0), up = true))
    }

    @Test
    fun `a quiet hours time steps by half an hour round the clock`() {
        assertEquals(LocalTime.of(22, 30), stepTime(LocalTime.of(22, 0), up = true))
        assertEquals(LocalTime.of(6, 30), stepTime(LocalTime.of(7, 0), up = false))
        assertEquals(LocalTime.of(0, 0), stepTime(LocalTime.of(23, 30), up = true))
        assertEquals(LocalTime.of(23, 30), stepTime(LocalTime.of(0, 0), up = false))
    }
}
