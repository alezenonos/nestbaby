package com.alezenonos.nestbaby.night

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.LocalTime

/** When a reminder rings on the phone of a parent who is off: not before the morning (design, Rules). */
class OffTurnsTest {
    private fun at(
        hour: Int,
        minute: Int = 0,
        day: Int = 25,
    ): LocalDateTime = LocalDateTime.of(2026, 12, day, hour, minute)

    private fun off(
        from: Int,
        to: Int,
    ) = OffTime(LocalTime.of(from, 0), LocalTime.of(to, 0))

    @Test
    fun `one that falls in the other parent's turn waits for the morning, not for this parent's turn`() {
        val second = OffTurns(off(22, 3))
        assertEquals(at(7, day = 26), second.ringTime(at(22)))
        assertEquals(at(7), second.ringTime(at(2, 59)))
        assertEquals(at(3), second.ringTime(at(3)))
        assertEquals(at(21, 59), second.ringTime(at(21, 59)))
        val first = OffTurns(off(3, 7))
        assertEquals(at(2, 59), first.ringTime(at(2, 59)))
        assertEquals(at(7), first.ringTime(at(3)))
        assertEquals(at(7), first.ringTime(at(7)))
    }

    @Test
    fun `a parent who is never off waits for nothing`() {
        assertEquals(at(2), OffTurns(null).ringTime(at(2)))
    }

    @Test
    fun `a swap counts for its own night only`() {
        val handedOver = OffTurns(off(3, 7), at(1), listOf(off(1, 7)))
        assertEquals(at(7), handedOver.ringTime(at(1, 30)))
        assertEquals(at(1, 30, day = 26), handedOver.ringTime(at(1, 30, day = 26)))
        val tookOver = OffTurns(off(22, 3), at(1))
        assertEquals(at(2), tookOver.ringTime(at(2)))
        assertEquals(at(7, day = 26), tookOver.ringTime(at(23)))
    }

    /** Alex, on until 03:00, hands over at 01:00, takes over at 02:00 and hands over again at 04:00. */
    @Test
    fun `swapping again keeps the time off from before`() {
        val usual = off(3, 7)
        val first = OffTurns(usual, at(1), listOf(off(1, 7))).following(OffTurns(usual))
        assertEquals(listOf(off(1, 7)), first.thatNight)
        val second = OffTurns(usual, at(2)).following(first)
        assertEquals(listOf(off(1, 2)), second.thatNight)
        assertEquals(at(7), second.ringTime(at(1, 30)))
        assertEquals(at(2), second.ringTime(at(2)))
        val third = OffTurns(usual, at(4), listOf(off(4, 7))).following(second)
        assertEquals(listOf(off(1, 2), off(4, 7)), third.thatNight)
        assertEquals(at(3), third.ringTime(at(3)))
        assertEquals(at(7), third.ringTime(at(4)))
    }

    /** Sam, off until 03:00, takes over at 01:00, hands back at 02:00 and takes over again at 04:00. */
    @Test
    fun `a turn taken early is not off time again after a later swap`() {
        val usual = off(22, 3)
        val first = OffTurns(usual, at(1), listOf(off(22, 1)))
        val back = OffTurns(usual, at(2), listOf(off(2, 7))).following(first)
        assertEquals(listOf(off(22, 1), off(2, 7)), back.thatNight)
        val again = OffTurns(usual, at(4), listOf(usual)).following(back)
        assertEquals(listOf(off(22, 1), off(2, 4)), again.thatNight)
        assertEquals(at(1, 30), again.ringTime(at(1, 30)))
    }

    @Test
    fun `the same swap told again changes nothing, and another night's swap starts afresh`() {
        val usual = off(3, 7)
        val twice = OffTurns(usual, at(2), listOf(off(1, 2)))
        assertEquals(twice, OffTurns(usual, at(2)).following(twice))
        val nextNight = OffTurns(usual, at(1, day = 26), listOf(off(1, 7)))
        assertEquals(nextNight, nextNight.following(twice))
        assertEquals(OffTurns(usual), OffTurns(usual).following(twice))
        assertEquals(twice, twice.following(null))
    }

    @Test
    fun `it is kept as text and read back`() {
        listOf(
            OffTurns(null),
            OffTurns(off(22, 3)),
            OffTurns(null, at(1), listOf(off(1, 7))),
            OffTurns(off(3, 7), at(4), listOf(off(1, 2), off(4, 7))),
            OffTurns(off(3, 7), at(1)),
        ).forEach { assertEquals(it, OffTurns.of(it.text())) }
        assertEquals(null, OffTurns.of(null))
        assertEquals(null, OffTurns.of("nonsense"))
    }
}
