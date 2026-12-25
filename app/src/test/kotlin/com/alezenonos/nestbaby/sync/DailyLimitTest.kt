package com.alezenonos.nestbaby.sync

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

// Expected values follow the daily entry limit design of 2026-12-25.
class DailyLimitTest {
    @Test
    fun `nothing is held back without a limit, or once the queue is empty`() {
        assertNull(heldChanges(limit = null, waiting = 3))
        assertNull(heldChanges(limit = DailyLimit.LOGGED, waiting = 0))
    }

    @Test
    fun `several waiting changes say how many, why, and to tell the others about medicine`() {
        val held = heldChanges(DailyLimit.LOGGED, waiting = 3)
        assertEquals("3 changes are only on this phone", held?.title)
        assertEquals(
            "Your family reached today's limit of 500 entries. They are safe here and will sync by tomorrow. " +
                "Until then, this phone and the others don't get each other's changes, " +
                "so tell the others about any medicine you give.",
            held?.text,
        )
    }

    @Test
    fun `one waiting change is spoken of as one`() {
        val held = heldChanges(DailyLimit.LOGGED, waiting = 1)
        assertEquals("1 change is only on this phone", held?.title)
        assertEquals(true, held?.text?.contains(" entries. It is safe here and will sync by tomorrow. "))
    }

    @Test
    fun `an import over its own limit names that limit and goes on from tomorrow`() {
        val held = heldChanges(DailyLimit.IMPORTED, waiting = 12_345)
        assertEquals("12,345 changes are only on this phone", held?.title)
        assertEquals(
            "Your family reached today's limit of 50,000 imported entries. They are safe here, " +
                "and more will sync from tomorrow. " +
                "Until then, this phone and the others don't get each other's changes, " +
                "so tell the others about any medicine you give.",
            held?.text,
        )
    }

    /** How many 20-second waits [untilAskingAgain] makes from [start], with the clock [jump] ahead after the first. */
    private fun waits(
        start: String,
        jump: Duration = Duration.ZERO,
    ): Int {
        var now = Instant.parse(start)
        var waits = 0
        runBlocking {
            untilAskingAgain({ now }) {
                now += Duration.ofSeconds(20)
                if (waits++ == 0) now += jump
            }
        }
        return waits
    }

    @Test
    fun `the server is asked again after 15 minutes`() {
        assertEquals(45, waits("2026-12-25T12:00:00Z"))
    }

    // The limit is per UTC day.
    @Test
    fun `it is asked again as soon as a new day starts`() {
        assertEquals(3, waits("2026-12-25T23:59:00Z"))
    }

    @Test
    fun `a phone that slept through the wait asks again on waking`() {
        assertEquals(1, waits("2026-12-25T12:00:00Z", jump = Duration.ofHours(7)))
    }

    @Test
    fun `a clock set back does not make the wait longer`() {
        assertEquals(1, waits("2026-12-25T12:00:00Z", jump = Duration.ofHours(-7)))
    }
}
