package com.alezenonos.nestbaby.reminders

import com.alezenonos.nestbaby.reminders.ReminderKind.FEED
import com.alezenonos.nestbaby.reminders.ReminderKind.FORGOT_FEED
import com.alezenonos.nestbaby.reminders.ReminderKind.FORGOT_NAPPY
import com.alezenonos.nestbaby.reminders.ReminderKind.NAPPY
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ReminderTextTest {
    private val today = LocalDate.of(2026, 12, 19)

    private fun at(
        hour: Int,
        minute: Int = 0,
        day: LocalDate = today,
    ): LocalDateTime = day.atTime(hour, minute)

    private fun text(
        kind: ReminderKind,
        since: LocalDateTime,
        now: LocalDateTime,
        lastSynced: LocalDateTime? = now,
    ) = reminderText(reminder(kind, since, now), now.atZone(nicosia).toInstant(), lastSynced, nicosia)

    @Test
    fun `a feed reminder says how long ago the last feed started`() {
        assertEquals(
            ReminderText("Last feed 3 h ago", "Started at 09:15. Tap to log a feed."),
            text(FEED, at(9, 15), at(12, 15), lastSynced = at(12)),
        )
    }

    @Test
    fun `a nappy reminder says how long ago the last nappy was changed`() {
        assertEquals(
            ReminderText("Last nappy 3 h 30 min ago", "Changed at 09:15. Tap to log a nappy."),
            text(NAPPY, at(9, 15), at(12, 45)),
        )
    }

    @Test
    fun `forgot to log asks whether a feed or a nappy was missed`() {
        assertEquals(
            ReminderText("No feed logged since 09:15", "Did you forget to log one? Tap to add it."),
            text(FORGOT_FEED, at(9, 15), at(15, 15)),
        )
        assertEquals(
            ReminderText("No nappy logged since 09:15", "Did you forget to log one? Tap to add it."),
            text(FORGOT_NAPPY, at(9, 15), at(15, 15)),
        )
    }

    @Test
    fun `a sync within the last 30 minutes adds nothing`() {
        assertEquals(
            "Started at 09:15. Tap to log a feed.",
            text(FEED, at(9, 15), at(12, 15), lastSynced = at(11, 45)).text,
        )
    }

    @Test
    fun `an older sync adds a line saying an entry may be missing`() {
        assertEquals(
            "Did you forget to log one? Tap to add it.\n" +
                "Last synced at 14:02, so an entry from the other parent may not be here yet.",
            text(FORGOT_FEED, at(8), at(14, 33), lastSynced = at(14, 2)).text,
        )
    }

    @Test
    fun `a phone that has never synced says so`() {
        assertEquals(
            "Changed at 08:00. Tap to log a nappy.\n" +
                "Not synced yet, so an entry from the other parent may not be here yet.",
            text(NAPPY, at(8), at(11), lastSynced = null).text,
        )
    }

    @Test
    fun `a reminder held over night counts the gap across midnight`() {
        val yesterday = today.minusDays(1)
        assertEquals(
            ReminderText("Last feed 7 h 10 min ago", "Started at 23:50. Tap to log a feed."),
            text(FEED, at(23, 50, day = yesterday), at(7)),
        )
    }

    // Issue 141: the clocks go from 03:00 to 04:00 on 28 March 2027, so 02:00 to 06:00 is three hours.
    @Test
    fun `the gap is the time that passed on the night the clocks change`() {
        val night = LocalDate.of(2027, 3, 28)
        assertEquals("Last feed 3 h ago", text(FEED, at(2, day = night), at(6, day = night)).title)
    }
}
