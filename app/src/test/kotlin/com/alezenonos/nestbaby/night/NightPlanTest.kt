package com.alezenonos.nestbaby.night

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Whose turn it is. Expected values are from the design: a night is 22:00 to 07:00. */
class NightPlanTest {
    private val parents = listOf("alex", "sam")
    private val plan = NightPlan("alex", LocalTime.of(3, 0), Soothe.HAND, Soothe.CUDDLE)

    private fun at(
        hour: Int,
        minute: Int = 0,
        day: Int = 25,
    ): LocalDateTime = LocalDateTime.of(2026, 12, day, hour, minute)

    @Test
    fun `a night runs from ten in the evening until seven, and is named after its evening`() {
        assertNull(nightOf(at(21, 59)))
        assertEquals(LocalDate.of(2026, 12, 25), nightOf(at(22)))
        assertEquals(LocalDate.of(2026, 12, 24), nightOf(at(0)))
        assertEquals(LocalDate.of(2026, 12, 24), nightOf(at(6, 59)))
        assertNull(nightOf(at(7)))
    }

    @Test
    fun `the first parent is on until they change over, then the other until the morning`() {
        assertEquals(Turn("alex", LocalTime.of(3, 0)), plan.turnAt(at(22), parents))
        assertEquals(Turn("alex", LocalTime.of(3, 0)), plan.turnAt(at(2, 59), parents))
        assertEquals(Turn("sam", LocalTime.of(7, 0)), plan.turnAt(at(3), parents))
        assertNull(plan.turnAt(at(12), parents))
    }

    @Test
    fun `changing over before midnight works the same`() {
        val early = plan.copy(swapAt = LocalTime.of(23, 30))
        assertEquals("alex", early.turnAt(at(23, 29), parents)?.on)
        assertEquals("sam", early.turnAt(at(23, 30), parents)?.on)
        assertEquals("sam", early.turnAt(at(1), parents)?.on)
    }

    @Test
    fun `without a time one parent is on all night`() {
        assertEquals(Turn("sam", LocalTime.of(7, 0)), plan.copy("sam", null).turnAt(at(23), parents))
    }

    @Test
    fun `after a swap the other is on until the morning, and the next night starts from the plan`() {
        val swapped = plan.copy(handedTo = "sam", handedAt = at(1, 10))
        assertEquals(Turn("sam", LocalTime.of(7, 0)), swapped.turnAt(at(1, 10), parents))
        assertEquals("sam", swapped.turnAt(at(6), parents)?.on)
        assertEquals("alex", swapped.turnAt(at(22), parents)?.on)
        val back = plan.copy(handedTo = "alex", handedAt = at(4))
        assertEquals(Turn("alex", LocalTime.of(7, 0)), back.turnAt(at(4, 30), parents))
    }

    @Test
    fun `whoever remains is on all night once the parent a plan names has left`() {
        val alone = listOf("sam")
        assertEquals(Turn("sam", LocalTime.of(7, 0)), plan.turnAt(at(23), alone))
        assertEquals(Turn("sam", LocalTime.of(7, 0)), plan.turnAt(at(4), alone))
        val swapped = plan.copy(handedTo = "alex", handedAt = at(1))
        assertEquals("sam", swapped.turnAt(at(2), alone)?.on)
        assertNull(plan.turnAt(at(23), emptyList()))
    }

    @Test
    fun `the parent who is off is told so, for the usual turns and for tonight`() {
        val usual = OffTime(LocalTime.of(3, 0), LocalTime.of(7, 0))
        assertEquals(OffTurns(usual), plan.offTurns("alex", parents))
        assertEquals(OffTurns(OffTime(LocalTime.of(22, 0), LocalTime.of(3, 0))), plan.offTurns("sam", parents))
        val allNight = plan.copy(swapAt = null)
        assertEquals(OffTurns(null), allNight.offTurns("alex", parents))
        assertEquals(
            OffTurns(OffTime(LocalTime.of(22, 0), LocalTime.of(7, 0))),
            allNight.offTurns("sam", parents),
        )
        val swapped = plan.copy(handedTo = "sam", handedAt = at(1, 10))
        val rest = OffTime(LocalTime.of(1, 10), LocalTime.of(7, 0))
        assertEquals(OffTurns(usual, at(1, 10), listOf(rest)), swapped.offTurns("alex", parents))
        assertEquals(
            OffTurns(
                OffTime(LocalTime.of(22, 0), LocalTime.of(3, 0)),
                at(1, 10),
                listOf(OffTime(LocalTime.of(22, 0), LocalTime.of(1, 10))),
            ),
            swapped.offTurns("sam", parents),
        )
    }

    /** A reminder from before the swap still waits for the morning (design, Rules). */
    @Test
    fun `whoever takes over was off until then`() {
        fun offThatNight(
            who: String,
            handedAt: LocalDateTime,
        ) = plan
            .copy(handedTo = who, handedAt = handedAt)
            .offTurns(who, parents)
            .thatNight
            .singleOrNull()
        val ten = LocalTime.of(22, 0)
        assertEquals(OffTime(ten, LocalTime.of(23, 30)), offThatNight("sam", at(23, 30)))
        assertEquals(OffTime(ten, LocalTime.of(3, 0)), offThatNight("sam", at(3)))
        assertEquals(OffTime(ten, LocalTime.of(3, 0)), offThatNight("sam", at(5)))
        assertNull(offThatNight("sam", at(22)))
        assertEquals(OffTime(LocalTime.of(3, 0), LocalTime.of(5, 0)), offThatNight("alex", at(5)))
        assertNull(offThatNight("alex", at(3)))
        assertNull(offThatNight("alex", at(2)))
        assertNull(offThatNight("alex", at(23)))
        val neverOff = plan.copy(swapAt = null, handedTo = "alex", handedAt = at(2)).offTurns("alex", parents)
        assertEquals(emptyList<OffTime>(), neverOff.thatNight)
    }

    @Test
    fun `a parent alone is never off`() {
        assertEquals(OffTurns(null), plan.offTurns("sam", listOf("sam")))
    }

    @Test
    fun `the time to change over moves in half hours and stays within the night`() {
        assertEquals(LocalTime.of(3, 30), stepSwap(LocalTime.of(3, 0), up = true))
        assertEquals(LocalTime.of(23, 30), stepSwap(LocalTime.of(0, 0), up = false))
        assertEquals(LocalTime.of(0, 0), stepSwap(LocalTime.of(23, 30), up = true))
        assertEquals(LocalTime.of(22, 30), stepSwap(LocalTime.of(22, 30), up = false))
        assertEquals(LocalTime.of(6, 30), stepSwap(LocalTime.of(6, 30), up = true))
    }

    @Test
    fun `the second step is any but the first`() {
        assertEquals(listOf(Soothe.HAND, Soothe.CLOSE, Soothe.SONG, Soothe.CUDDLE), plan.firstChoices())
        assertEquals(Soothe.MILK, plan.using(ReadyPlan.SHARE).firstChoices().last())
        assertEquals(Soothe.FAR, plan.using(ReadyPlan.BACK).firstChoices().last())
        assertEquals(listOf(Soothe.CUDDLE, Soothe.MILK, Soothe.SONG, Soothe.CLOSE), thenChoices(Soothe.HAND))
        assertEquals(listOf(Soothe.MILK, Soothe.HAND, Soothe.SONG, Soothe.CLOSE), thenChoices(Soothe.CUDDLE))
    }

    @Test
    fun `the Family tab says who is on`() {
        val name = { id: String -> if (id == "alex") "Alex" else "Sam" }
        assertEquals("Alex until 03:00, then Sam", plan.summary(parents, name))
        assertEquals("Sam all night", plan.copy("sam", null).summary(parents, name))
        assertEquals("Sam all night", plan.summary(listOf("sam"), name))
    }

    @Test
    fun `the form starts from the plan, or from the first that fits the age`() {
        val usual = NightPlan("sam", LocalTime.of(3, 0), Soothe.HAND, Soothe.CUDDLE)
        val young = usual.using(ReadyPlan.SHARE)
        assertEquals(young, draftPlan(null, "sam", parents, listOf(ReadyPlan.SHARE)))
        assertEquals(usual, draftPlan(null, "sam", parents, emptyList()))
        assertEquals(usual.copy(swapAt = null), draftPlan(null, "sam", listOf("sam"), emptyList()))
        assertEquals(plan, draftPlan(plan, "sam", parents, listOf(ReadyPlan.SHARE)))
        assertEquals(plan.copy(firstOn = "sam"), draftPlan(plan, "sam", listOf("sam"), emptyList()))
    }

    @Test
    fun `picking the second step as the first gives another second one`() {
        val gentle = plan.copy(firstStep = Soothe.HAND, thenStep = Soothe.CUDDLE)
        assertEquals(gentle.copy(firstStep = Soothe.SONG), gentle.beginningWith(Soothe.SONG))
        val swapped = gentle.beginningWith(Soothe.CUDDLE)
        assertEquals(Soothe.CUDDLE to Soothe.MILK, swapped.firstStep to swapped.thenStep)
    }

    @Test
    fun `the first turn ends at the swap, or in the morning`() {
        assertEquals(LocalTime.of(3, 0), plan.firstTurnEnds(parents))
        assertEquals(LocalTime.of(7, 0), plan.firstTurnEnds(listOf("alex")))
    }
}
