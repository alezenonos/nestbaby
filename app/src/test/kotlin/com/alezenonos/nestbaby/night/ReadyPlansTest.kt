package com.alezenonos.nestbaby.night

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Which ready-made plans fit which age. The ages are the published guidance's, listed in the design: no settling
 * method under 6 months, a night feed until 12, staying close until 18, moving back until 5 years.
 */
class ReadyPlansTest {
    private val born = LocalDate.of(2026, 1, 31)
    private val morning = LocalDateTime.of(2026, 12, 25, 8, 0)
    private val chosen = LocalDate.of(2026, 12, 22)
    private val plan = NightPlan("alex", LocalTime.of(3, 0), Soothe.HAND, Soothe.CUDDLE, since = chosen)

    private fun offered(on: LocalDate) = readyPlans(born, on)

    @Test
    fun `the plans on offer follow the baby's age, to the day`() {
        val young = listOf(ReadyPlan.SHARE)
        val half = listOf(ReadyPlan.CLOSE, ReadyPlan.CLOSE_MILK, ReadyPlan.BACK)
        val one = listOf(ReadyPlan.CLOSE, ReadyPlan.BACK)
        val toddler = listOf(ReadyPlan.BACK)
        assertEquals(young, offered(born))
        assertEquals(young, offered(LocalDate.of(2026, 7, 30)))
        assertEquals(half, offered(LocalDate.of(2026, 7, 31)))
        assertEquals(half, offered(LocalDate.of(2027, 1, 30)))
        assertEquals(one, offered(LocalDate.of(2027, 1, 31)))
        assertEquals(one, offered(LocalDate.of(2027, 7, 30)))
        assertEquals(toddler, offered(LocalDate.of(2027, 7, 31)))
        assertEquals(toddler, offered(LocalDate.of(2031, 1, 30)))
        assertEquals(emptyList<ReadyPlan>(), offered(LocalDate.of(2031, 1, 31)))
    }

    /** Before the day it counts from, as for a baby born early and counted from the due date. */
    @Test
    fun `a baby not yet at the day the age counts from gets the youngest plan`() {
        assertEquals(listOf(ReadyPlan.SHARE), offered(born.minusDays(40)))
    }

    @Test
    fun `a ready-made plan brings its steps`() {
        val steps = ReadyPlan.entries.associateWith { ready -> plan.using(ready).let { it.firstStep to it.thenStep } }
        val expected =
            mapOf(
                ReadyPlan.SHARE to (Soothe.MILK to Soothe.CUDDLE),
                ReadyPlan.CLOSE to (Soothe.HAND to Soothe.CUDDLE),
                ReadyPlan.CLOSE_MILK to (Soothe.HAND to Soothe.MILK),
                ReadyPlan.BACK to (Soothe.HAND to Soothe.CUDDLE),
            )
        assertEquals(expected, steps)
        assertEquals(plan.copy(ready = ReadyPlan.CLOSE), plan.using(ReadyPlan.CLOSE))
    }

    @Test
    fun `under 6 months it says there is no settling method, and staying close names the baby`() {
        assertEquals(
            "No settling method: at this age babies need to feed at night.",
            ReadyPlan.SHARE.says("Mia"),
        )
        assertEquals("Stay within reach until Mia sleeps.", ReadyPlan.CLOSE.says("Mia"))
    }

    @Test
    fun `an edited plan says so, and moving back is not an edit`() {
        val back = plan.using(ReadyPlan.BACK)
        assertFalse(back.edited)
        assertFalse(back.copy(firstStep = Soothe.CLOSE).edited)
        assertFalse(back.copy(firstStep = Soothe.FAR).edited)
        assertTrue(back.copy(firstStep = Soothe.SONG).edited)
        assertTrue(back.copy(thenStep = Soothe.MILK).edited)
        val close = plan.using(ReadyPlan.CLOSE)
        assertFalse(close.edited)
        assertTrue(close.copy(firstStep = Soothe.CLOSE).edited)
        assertTrue(close.copy(thenStep = Soothe.SONG).edited)
        assertFalse(plan.edited)
    }

    @Test
    fun `after three nights the morning asks whether to move back`() {
        val back = plan.using(ReadyPlan.BACK)
        val ask = back.asks("Mia", born, morning)
        assertEquals("Ready to move back a little?", ask?.question)
        assertEquals(PlanAnswer("Yes", back.copy(firstStep = Soothe.CLOSE, since = morning.toLocalDate())), ask?.yes)
        assertEquals(PlanAnswer("Not yet", back.copy(since = morning.toLocalDate())), ask?.no)
        val further = back.copy(firstStep = Soothe.CLOSE).asks("Mia", born, morning)
        assertEquals(Soothe.FAR, further?.yes?.plan?.firstStep)
        assertEquals("From tonight, stay close without touching.", ask?.detail)
        assertEquals("From tonight, leave a little more space between your bed and the cot.", further?.detail)
        val chair = back.copy(firstStep = Soothe.CLOSE, cot = Cot.OWN_ROOM).asks("Mia", born, morning)
        assertEquals("From tonight, sit a little nearer the door.", chair?.detail)
        assertNull(back.copy(firstStep = Soothe.FAR).asks("Mia", born, morning))
    }

    @Test
    fun `moving back to what was the second step brings another second step`() {
        val back = plan.using(ReadyPlan.BACK).copy(thenStep = Soothe.CLOSE)
        val moved = back.asks("Mia", born, morning)?.yes?.plan
        assertEquals(Soothe.CLOSE to Soothe.CUDDLE, moved?.firstStep to moved?.thenStep)
    }

    @Test
    fun `it asks only in the morning, after three nights, about moving back`() {
        val back = plan.using(ReadyPlan.BACK)
        assertNull(back.copy(since = LocalDate.of(2026, 12, 23)).asks("Mia", born, morning))
        assertNull(back.copy(since = null).asks("Mia", born, morning))
        assertNull(back.asks("Mia", born, morning.withHour(12)))
        assertNull(back.asks("Mia", born, morning.withHour(6)))
        assertNull(back.copy(firstStep = Soothe.SONG).asks("Mia", born, morning))
        assertNull(plan.using(ReadyPlan.CLOSE).asks("Mia", born, morning))
        assertNull(plan.asks("Mia", born, morning))
    }

    @Test
    fun `a plan the baby has outgrown is offered a new one, by day only`() {
        val today = LocalDateTime.of(2026, 7, 31, 21, 59)
        val share = plan.using(ReadyPlan.SHARE)
        assertNull(share.asks("Mia", born, today.minusDays(1)))
        val ask = share.asks("Mia", born, today)
        assertEquals("Mia is old enough for a new night plan", ask?.question)
        assertEquals("Stay close: Stay within reach until Mia sleeps.", ask?.detail)
        assertEquals(
            PlanAnswer("Use the new plan", share.using(ReadyPlan.CLOSE).copy(since = today.toLocalDate())),
            ask?.yes,
        )
        // Kept, it is the parents' own, and the app does not ask again.
        assertEquals(PlanAnswer("Keep ours", share.copy(ready = null)), ask?.no)
        assertNull(ask?.no?.plan?.asks("Mia", born, today))
        assertNull(share.asks("Mia", born, today.withHour(22)))
        assertNull(share.asks("Mia", born, today.withHour(6)))
        assertEquals("Mia is old enough for a new night plan", share.asks("Mia", born, today.withHour(7))?.question)
    }

    @Test
    fun `with no ready-made plan left there is nothing to offer`() {
        assertNull(plan.using(ReadyPlan.CLOSE).asks("Mia", LocalDate.of(2020, 1, 1), morning))
    }

    @Test
    fun `the nights with a first step are counted from the day it was chosen`() {
        val today = LocalDate.of(2026, 12, 25)
        val back = plan.using(ReadyPlan.BACK)
        assertEquals(today, back.copy(since = null).countedFrom(null, today).since)
        assertEquals(back.since, back.copy(swapAt = null).countedFrom(back, today).since)
        assertEquals(today, back.copy(firstStep = Soothe.CLOSE).countedFrom(back, today).since)
        assertEquals(today, back.countedFrom(plan, today).since)
    }
}
