package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** In Cyprus, 25 October 2026: 04:00 becomes 03:00 at 01:00 UTC. 29 March 2026: 03:00 becomes 04:00 at 01:00 UTC. */
class MomentsTest {
    private val nicosia = ZoneId.of("Asia/Nicosia")
    private val halfPastThree = LocalDateTime.of(2026, 10, 25, 3, 30)

    private fun LocalDateTime.by(now: String) = momentBy(Instant.parse(now), nicosia).toString()

    @Test
    fun `a time that comes twice is the last one that has been`() {
        assertEquals("2026-10-25T00:30:00Z", halfPastThree.by("2026-10-25T00:30:00Z"))
        assertEquals("2026-10-25T00:30:00Z", halfPastThree.by("2026-10-25T01:29:59Z"))
        assertEquals("2026-10-25T01:30:00Z", halfPastThree.by("2026-10-25T01:30:00Z"))
        assertEquals("2026-10-25T01:30:00Z", halfPastThree.by("2026-10-26T12:00:00Z"))
    }

    @Test
    fun `before either has been it is the first`() {
        assertEquals("2026-10-25T00:30:00Z", halfPastThree.by("2026-10-24T20:00:00Z"))
    }

    @Test
    fun `any other time is the one moment it is`() {
        assertEquals("2026-10-24T23:59:00Z", halfPastThree.withHour(2).withMinute(59).by("2026-10-26T12:00:00Z"))
        assertEquals("2026-10-25T02:00:00Z", halfPastThree.withHour(4).withMinute(0).by("2026-10-26T12:00:00Z"))
    }

    // The clock never showed 03:30 that night; an hour later is what the rest of the app does with it.
    @Test
    fun `a time the clocks skipped is an hour later`() {
        val skipped = LocalDateTime.of(2026, 3, 29, 3, 30)
        assertEquals("2026-03-29T01:30:00Z", skipped.by("2026-03-30T12:00:00Z"))
    }
}
