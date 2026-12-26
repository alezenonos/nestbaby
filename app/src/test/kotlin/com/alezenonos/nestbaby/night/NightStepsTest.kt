package com.alezenonos.nestbaby.night

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.LocalTime

/** What the night screen says and where each button leads, from the approved sketch. */
class NightStepsTest {
    private val now = LocalDateTime.of(2026, 12, 25, 2, 31)
    private val plan = NightPlan("alex", LocalTime.of(3, 0), Soothe.HAND, Soothe.CUDDLE, cot = Cot.OWN_ROOM)
    private val night = Night("Mia", plan, LocalTime.of(3, 0), other = "Sam", lastFed = "Last fed 20:40, 240 ml")

    private val bed = night.copy(plan = plan.copy(cot = Cot.BESIDE))

    private fun NightSays.buttons() = listOf(main?.label, quiet?.label)

    @Test
    fun `it opens on one instruction with the last feed in small print`() {
        val says = night.says(NightStage.FIRST, now)
        assertEquals("You're on until 03:00", says.top)
        assertEquals("Sit by the cot. Rest a hand on Mia.", says.instruction)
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
        assertEquals("Last fed 20:40, 240 ml\nGetting sleepy? Put Mia down first.", then.note)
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
                Soothe.HAND to ("Sit by the cot. Rest a hand on Mia." to NightPicture.HAND),
                Soothe.CLOSE to ("Sit by the cot. No touching." to NightPicture.CLOSE),
                Soothe.FAR to ("Sit nearer the door. Just be there." to NightPicture.FAR),
                Soothe.SONG to ("Sit by the cot. Hum or sing." to NightPicture.SONG),
                Soothe.CUDDLE to ("Pick Mia up. Cuddle until calm." to NightPicture.CUDDLE),
                Soothe.MILK to ("Hungry? Feed Mia, lights low." to NightPicture.MILK),
            )
        assertEquals(expected, said)
    }

    @Test
    fun `with the cot by the bed the parent starts from bed`() {
        val said =
            listOf(Soothe.HAND, Soothe.CLOSE, Soothe.FAR, Soothe.SONG).map {
                val says = bed.copy(plan = bed.plan.copy(firstStep = it)).says(NightStage.FIRST, now)
                says.instruction to says.picture
            }
        val expected =
            listOf(
                "Stay in bed. Rest a hand on Mia." to NightPicture.BED_HAND,
                "Stay in bed. No touching." to NightPicture.BED_CLOSE,
                "Stay in bed. Just be there." to NightPicture.BED_FAR,
                "Stay in bed. Hum or sing." to NightPicture.BED_SONG,
            )
        assertEquals(expected, said)
        assertEquals("Wake Sam. Swap sides.", bed.says(NightStage.SWAP, now).instruction)
        val cuddle = bed.copy(lastFed = null).says(NightStage.THEN, now)
        assertEquals("Pick Mia up. Cuddle until calm." to NightPicture.CUDDLE, cuddle.instruction to cuddle.picture)
        assertEquals("Put Mia back in the cot before you lie down.", cuddle.note)
    }

    /** Under 6 months the plan begins with a feed; calm after the cuddle, the baby goes down to sleep. */
    @Test
    fun `when the plan begins with milk, a cuddle ends with the baby asleep`() {
        val share = night.copy(plan = plan.using(ReadyPlan.SHARE))
        val fed = share.says(NightStage.FIRST, now)
        assertEquals("Hungry? Feed Mia, lights low.", fed.instruction)
        assertEquals("Last fed 20:40, 240 ml\nGetting sleepy? Put Mia down first.", fed.note)
        val then = share.says(NightStage.THEN, now)
        assertEquals(NightButton("Mia's asleep", NightTap.Go(NightStage.ASLEEP)), then.main)
    }

    @Test
    fun `milk as the second step is an offer`() {
        val milk = night.copy(plan = plan.using(ReadyPlan.CLOSE_MILK)).says(NightStage.THEN, now)
        assertEquals("Offer Mia some milk.", milk.instruction)
        assertEquals("Mia's calm", milk.main?.label)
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
