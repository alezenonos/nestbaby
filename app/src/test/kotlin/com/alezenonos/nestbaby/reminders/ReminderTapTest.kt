package com.alezenonos.nestbaby.reminders

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ReminderTapTest {
    @Test
    fun `feed reminders and questions open the feed choices`() {
        assertEquals(ReminderTap.FEED, ReminderTap.of(ReminderKind.FEED))
        assertEquals(ReminderTap.FEED, ReminderTap.of(ReminderKind.FORGOT_FEED))
    }

    @Test
    fun `nappy reminders and questions open the nappy form`() {
        assertEquals(ReminderTap.NAPPY, ReminderTap.of(ReminderKind.NAPPY))
        assertEquals(ReminderTap.NAPPY, ReminderTap.of(ReminderKind.FORGOT_NAPPY))
    }

    @Test
    fun `a tap is read back from its name and nothing else`() {
        assertEquals(ReminderTap.NAPPY, ReminderTap.named("NAPPY"))
        assertEquals(ReminderTap.FEED, ReminderTap.named("FEED"))
        assertNull(ReminderTap.named(null))
        assertNull(ReminderTap.named("MEDICINE"))
    }
}
