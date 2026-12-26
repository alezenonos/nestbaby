package com.alezenonos.nestbaby.night

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.LocalTime

/** What the night screen says and where each button leads, from the approved sketch. */
class NightStepsTest {
    private val now = LocalDateTime.of(2026, 12, 25, 2, 31)
    private val plan = NightPlan("alex", LocalTime.of(3, 0), Soothe.HAND, Soothe.CUDDLE)
    private val night = Night("Mia", plan, LocalTime.of(3, 0), other = "Sam", lastFed = "Last fed 20:40, 240 ml")

    private fun NightSays.buttons() = listOf(main?.label, quiet?.label)

    @Test
    fun `it opens on one instruction with the last feed in small print`() {
        val says = night.says(NightStage.FIRST, now)
        assertEquals("You're on until 03:00", says.top)
        assertEquals("Sit by the cot. Hand on Mia's back.", says.instruction)
        assertEquals(NightPicture.HAND, says.picture)
        assertEquals(listOf("Mia's asleep", "Not working"), says.buttons())
        assertEquals("Last fed 20:40, 240 ml", says.note)
    }

    @Test
    fun `not working leads to the second step, then to a swap`() {
        val first = night.says(NightStage.FIRST, now)
        assertEquals(NightTap.Go(NightStage.THEN), first.quiet?.tap)
        val then = night.says(NightStage.THEN, now)
        assertEquals("Pick Mia up. Cuddle until calm.", then.instruction)
        assertEquals(NightPicture.CUDDLE, then.picture)
        assertEquals(listOf("Mia's calm", "Not working"), then.buttons())
        assertEquals("Last fed 20:40, 240 ml", then.note)
        // Calm in their arms is not asleep in the cot: back to the first step.
        assertEquals(NightTap.Go(NightStage.FIRST), then.main?.tap)
        assertEquals(NightTap.Go(NightStage.SWAP), then.quiet?.tap)
        val swap = night.says(NightStage.SWAP, now)
        assertEquals("You've done enough", swap.top)
        assertEquals("Wake Sam. Swap.", swap.instruction)
        assertEquals(NightPicture.SWAP, swap.picture)
        assertEquals(listOf("We swapped", "Try again from the start"), swap.buttons())
        assertEquals(NightTap.Swapped, swap.main?.tap)
        assertEquals(NightTap.Go(NightStage.FIRST), swap.quiet?.tap)
        assertEquals("Seems ill or in pain? Stop the plan and get help.", swap.note)
    }

    @Test
    fun `asleep says well done, and one tap starts again`() {
        assertEquals(NightTap.Go(NightStage.ASLEEP), night.says(NightStage.FIRST, now).main?.tap)
        val says = night.says(NightStage.ASLEEP, now)
        assertEquals("02:31", says.top)
        assertEquals("Well done. Go back to bed.", says.instruction)
        assertEquals(NightPicture.SLEEP, says.picture)
        assertEquals(listOf("Mia woke again", null), says.buttons())
        assertEquals(NightTap.Go(NightStage.FIRST), says.main?.tap)
        assertEquals("The screen goes dark by itself.", says.note)
    }

    @Test
    fun `a second step in the cot can end with the baby asleep`() {
        val cot = night.copy(plan = plan.copy(firstStep = Soothe.CUDDLE, thenStep = Soothe.SONG))
        assertEquals("Mia's asleep", cot.says(NightStage.FIRST, now).main?.label)
        val then = cot.says(NightStage.THEN, now)
        assertEquals("Mia's asleep", then.main?.label)
        assertEquals(NightTap.Go(NightStage.ASLEEP), then.main?.tap)
    }

    @Test
    fun `every step has its own words and picture`() {
        val said =
            Soothe.entries.associateWith {
                val says = night.copy(plan = plan.copy(firstStep = it)).says(NightStage.FIRST, now)
                says.instruction to says.picture
            }
        val expected =
            mapOf(
                Soothe.HAND to ("Sit by the cot. Hand on Mia's back." to NightPicture.HAND),
                Soothe.CLOSE to ("Sit close. Don't touch, just be there." to NightPicture.CLOSE),
                Soothe.SONG to ("Sit by the cot. Hum or sing." to NightPicture.SONG),
                Soothe.CUDDLE to ("Pick Mia up. Cuddle until calm." to NightPicture.CUDDLE),
                Soothe.MILK to ("Offer Mia some milk." to NightPicture.MILK),
            )
        assertEquals(expected, said)
    }

    @Test
    fun `without a feed there is no small print`() {
        assertNull(night.copy(lastFed = null).says(NightStage.FIRST, now).note)
    }

    @Test
    fun `a parent alone takes a break instead of swapping`() {
        val says = night.copy(other = null).says(NightStage.SWAP, now)
        assertEquals("Lay Mia in the cot. Take a short break.", says.instruction)
        assertEquals(listOf("Start again", null), says.buttons())
        assertEquals(NightTap.Go(NightStage.FIRST), says.main?.tap)
        assertEquals("Seems ill or in pain? Stop the plan and get help.", says.note)
    }

    @Test
    fun `off duty it sends the parent back to sleep, and lets them take over`() {
        val says = offDuty("Sam")
        assertEquals("Sam is on", says.top)
        assertEquals("You're off. Go back to sleep.", says.instruction)
        assertEquals(listOf(null, "I'm getting up instead"), says.buttons())
        assertEquals(NightTap.TakeOver, says.quiet?.tap)
        assertEquals("This phone stays quiet.", says.note)
    }

    @Test
    fun `opened again after sleep, or half an hour later, it starts from the first step`() {
        assertEquals(NightStage.FIRST, NightStage.ASLEEP.reopened(now, now.plusMinutes(1)))
        assertEquals(NightStage.THEN, NightStage.THEN.reopened(now, now.plusMinutes(29)))
        assertEquals(NightStage.FIRST, NightStage.THEN.reopened(now, now.plusMinutes(30)))
        assertEquals(NightStage.FIRST, NightStage.SWAP.reopened(now, now.plusHours(3)))
    }
}
