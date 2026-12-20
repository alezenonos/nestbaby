package com.alezenonos.nestbaby.reminders

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

// Owner, 2026-12-20: ring on time when the phone allows exact alarms, ring approximately otherwise, and make
// it clear which one is in effect.
class AlarmTimingTest {
    @Test
    fun `exact alarms allowed means reminders ring on time`() {
        assertEquals(AlarmTiming.EXACT, alarmTiming(exactAllowed = true))
        assertEquals("Reminders ring on time.", AlarmTiming.EXACT.note)
    }

    @Test
    fun `exact alarms not allowed means reminders may ring late, and says how to change that`() {
        assertEquals(AlarmTiming.APPROXIMATE, alarmTiming(exactAllowed = false))
        val note = AlarmTiming.APPROXIMATE.note
        assertTrue("may ring late" in note, note)
        // Android gives no upper bound on an inexact alarm's delay while the phone dozes, so promise none.
        assertTrue("hour" !in note, note)
        assertTrue("Alarms & reminders" in note, note)
    }
}
