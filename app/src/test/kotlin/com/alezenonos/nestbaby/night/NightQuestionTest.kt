package com.alezenonos.nestbaby.night

import com.alezenonos.nestbaby.family.FamilyMember
import com.alezenonos.nestbaby.family.FamilyView
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** Which questions the night plan asks of which family. */
class NightQuestionTest {
    private val ready = listOf(ReadyPlan.CLOSE, ReadyPlan.BACK)

    private fun family(vararg parents: String) =
        FamilyView(
            "alex",
            "family-1",
            "child-1",
            "Mia",
            LocalDate.of(2026, 1, 31),
            isOwner = true,
            parents.map { FamilyMember(it, it, "parent", null) },
        )

    @Test
    fun `two parents are asked who is on, where the baby sleeps and which plan`() {
        val asked = questionsFor(family("alex", "sam"), ready, changing = false)
        assertEquals(listOf(NightQuestion.WHO, NightQuestion.WHERE, NightQuestion.PLAN), asked)
    }

    @Test
    fun `a parent alone is not asked about turns`() {
        val asked = questionsFor(family("alex"), ready, changing = false)
        assertEquals(listOf(NightQuestion.WHERE, NightQuestion.PLAN), asked)
    }

    @Test
    fun `changing a step adds the two steps`() {
        assertEquals(NightQuestion.entries, questionsFor(family("alex", "sam"), ready, changing = true))
    }

    @Test
    fun `past the ages with a ready-made plan, the parents pick the steps themselves`() {
        val asked = questionsFor(family("alex", "sam"), emptyList(), changing = false)
        assertEquals(listOf(NightQuestion.WHO, NightQuestion.WHERE, NightQuestion.FIRST, NightQuestion.THEN), asked)
    }
}
