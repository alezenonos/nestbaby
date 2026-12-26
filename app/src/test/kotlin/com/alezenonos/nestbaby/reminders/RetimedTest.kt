package com.alezenonos.nestbaby.reminders

import com.alezenonos.nestbaby.reminders.ReminderKind.FEED
import com.alezenonos.nestbaby.reminders.ReminderKind.FORGOT_FEED
import com.alezenonos.nestbaby.reminders.ReminderKind.FORGOT_NAPPY
import com.alezenonos.nestbaby.reminders.ReminderKind.NAPPY
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

class RetimedTest {
    private val day = LocalDate.of(2026, 12, 19)

    private fun at(hour: Int) = day.atTime(hour, 0)

    private val night = QuietHours(LocalTime.of(22, 0), LocalTime.of(7, 0))

    @Test
    fun `each kind is timed from its own interval, soonest first`() {
        // Feed after 2 h, nappy after 3 h, forgot after 6 h, all from an entry at 08:00.
        val settings = ReminderSettings(Duration.ofHours(2), Duration.ofHours(3), Duration.ofHours(6))
        val saved =
            listOf(
                reminder(FORGOT_NAPPY, at(8), at(20)),
                reminder(FORGOT_FEED, at(8), at(20)),
                reminder(NAPPY, at(8), at(20)),
                reminder(FEED, at(8), at(20)),
            )
        assertEquals(
            listOf(
                reminder(FEED, at(8), at(10)),
                reminder(NAPPY, at(8), at(11)),
                reminder(FORGOT_FEED, at(8), at(14)),
                reminder(FORGOT_NAPPY, at(8), at(14)),
            ),
            retimed(saved, settings, nicosia),
        )
    }

    @Test
    fun `quiet hours hold a reminder on the clock it is read on`() {
        // Design: a reminder due in quiet hours rings when they end. Due 05:00, so 07:00.
        val settings = ReminderSettings(feedAfter = Duration.ofHours(3), quiet = night)
        val saved = listOf(reminder(FEED, at(2), at(9)))
        assertEquals(listOf(reminder(FEED, at(2), at(7))), retimed(saved, settings, nicosia))
    }

    @Test
    fun `a reminder whose kind is switched off keeps its time`() {
        val saved = listOf(reminder(NAPPY, at(8), at(11)))
        assertEquals(saved, retimed(saved, ReminderSettings(), nicosia))
    }
}
