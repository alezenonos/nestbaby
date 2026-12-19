package com.alezenonos.nestbaby.reminders

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId

class PhoneTimeTest {
    @Test
    fun `an instant reads as the time on the phone's clock in its zone`() {
        // 2026-12-19 12:02 UTC is 14:02 in Nicosia (UTC+2 in winter).
        val millis = 1_797_681_720_000L
        assertEquals(LocalDateTime.of(2026, 12, 19, 14, 2), phoneTime(millis, ZoneId.of("Asia/Nicosia")))
        assertEquals(LocalDateTime.of(2026, 12, 19, 12, 2), phoneTime(millis, ZoneId.of("UTC")))
    }
}
