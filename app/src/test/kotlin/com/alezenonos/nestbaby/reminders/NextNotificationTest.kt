package com.alezenonos.nestbaby.reminders

import com.alezenonos.nestbaby.reminders.ReminderKind.FEED
import com.alezenonos.nestbaby.reminders.ReminderKind.FORGOT_FEED
import com.alezenonos.nestbaby.reminders.ReminderKind.FORGOT_NAPPY
import com.alezenonos.nestbaby.reminders.ReminderKind.NAPPY
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate

class NextNotificationTest {
    private val day = LocalDate.of(2026, 12, 19)

    private fun at(
        hour: Int,
        minute: Int = 0,
    ) = day.atTime(hour, minute)

    @Test
    fun `nothing due means nothing to show`() {
        assertNull(nextNotification(emptyList()))
    }

    @Test
    fun `the soonest reminder is shown first`() {
        val due = listOf(Reminder(NAPPY, at(8), at(11)), Reminder(FEED, at(9), at(12)))
        assertEquals(Notification(Reminder(NAPPY, at(8), at(11)), emptyList()), nextNotification(due))
    }

    @Test
    fun `a feed reminder and a forgot-feed question at the same time show only the question`() {
        val feed = Reminder(FEED, at(21, 30), at(7))
        val forgot = Reminder(FORGOT_FEED, at(21, 30), at(7))
        assertEquals(Notification(forgot, listOf(feed)), nextNotification(listOf(feed, forgot)))
    }

    @Test
    fun `the same holds for nappies`() {
        val nappy = Reminder(NAPPY, at(20), at(7))
        val forgot = Reminder(FORGOT_NAPPY, at(20), at(7))
        assertEquals(Notification(forgot, listOf(nappy)), nextNotification(listOf(nappy, forgot)))
    }

    @Test
    fun `a feed and a nappy reminder at the same time stay separate`() {
        val feed = Reminder(FEED, at(4), at(7))
        val nappy = Reminder(NAPPY, at(4), at(7))
        assertEquals(Notification(feed, emptyList()), nextNotification(listOf(feed, nappy)))
    }

    @Test
    fun `a forgot question at a different time does not swallow the reminder`() {
        val feed = Reminder(FEED, at(9), at(12))
        val forgot = Reminder(FORGOT_FEED, at(9), at(15))
        assertEquals(Notification(feed, emptyList()), nextNotification(listOf(feed, forgot)))
    }
}
