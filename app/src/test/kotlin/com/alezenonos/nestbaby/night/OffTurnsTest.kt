package com.alezenonos.nestbaby.night

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate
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
        val night = LocalDate.of(2026, 12, 24)
        val handedOver = OffTurns(off(3, 7), night, off(1, 7))
        assertEquals(at(7), handedOver.ringTime(at(1, 30)))
        assertEquals(at(1, 30, day = 26), handedOver.ringTime(at(1, 30, day = 26)))
        val tookOver = OffTurns(off(22, 3), night, null)
        assertEquals(at(2), tookOver.ringTime(at(2)))
        assertEquals(at(7, day = 26), tookOver.ringTime(at(23)))
    }

    @Test
    fun `it is kept as text and read back`() {
        val night = LocalDate.of(2026, 12, 24)
        listOf(
            OffTurns(null),
            OffTurns(off(22, 3)),
            OffTurns(null, night, off(1, 7)),
            OffTurns(off(3, 7), night, null),
        ).forEach { assertEquals(it, OffTurns.of(it.text())) }
        assertEquals(null, OffTurns.of(null))
        assertEquals(null, OffTurns.of("nonsense"))
    }
}
