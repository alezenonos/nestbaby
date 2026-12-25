package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** The health profile's rules, from its design (health-profile-design). Everything here is made up. */
class HealthItemTest {
    private val egg = HealthItem(HealthKind.ALLERGY, "Egg", shared = true)
    private val milk = HealthItem(HealthKind.ALLERGY, "Cow's milk", shared = false)
    private val rash = HealthItem(HealthKind.CONDITION, "Nappy rash", cream = "Barrier cream", shared = true)
    private val dry = HealthItem(HealthKind.CONDITION, "dry skin", shared = false, endedOn = LocalDate.of(2026, 11, 20))
    private val cold = dry.copy(name = "Cold", endedOn = LocalDate.of(2026, 12, 3))

    @Test
    fun `allergies and conditions are listed apart, by name, and what is better is past, latest first`() {
        val items = listOf(rash, dry, egg, cold, milk, rash.copy(name = "dry patch"))
        assertEquals(listOf("Cow's milk", "Egg"), items.allergies().map { it.name })
        assertEquals(listOf("dry patch", "Nappy rash"), items.currentConditions().map { it.name })
        assertEquals(listOf("Cold", "dry skin"), items.pastConditions().map { it.name })
    }

    @Test
    fun `guests see allergies until a parent turns that off for all of them`() {
        assertTrue(emptyList<HealthItem>().allergiesShared(), "the first one is shared")
        assertTrue(listOf(milk, rash).allergiesShared().not())
        assertTrue(listOf(egg).allergiesShared())
    }

    /** Brought in or added offline, one may differ: a parent must not think a carer knows about a hidden one. */
    @Test
    fun `the switch is on only when guests see every allergy, and says how many they see`() {
        assertTrue(listOf(egg, milk).allergiesShared().not())
        assertEquals("Guests see 1 of 2. Turn on to share them all", listOf(egg, milk, rash).allergySharing())
        assertEquals("They see each allergy and what to do", listOf(egg, rash).allergySharing())
        assertEquals("Only parents see allergies", listOf(milk, rash).allergySharing())
    }

    @Test
    fun `the family tab says how much there is, and not what`() {
        assertEquals("2 allergies, 1 current condition", listOf(egg, milk, rash, dry).profileSummary())
        assertEquals("1 allergy", listOf(egg).profileSummary())
        assertEquals("2 current conditions", listOf(rash, rash).profileSummary())
        assertEquals("Allergies and conditions", listOf(dry).profileSummary())
        assertEquals("Allergies and conditions", emptyList<HealthItem>().profileSummary())
    }

    @Test
    fun `a care note is the cream and when to put it on, whichever there is`() {
        assertEquals("Barrier cream · At every change", rash.copy(creamWhen = "At every change").care)
        assertEquals("Barrier cream", rash.care)
        assertEquals("At bedtime", rash.copy(cream = "", creamWhen = "At bedtime").care)
        assertEquals("", egg.care)
    }

    @Test
    fun `only a name is needed, and spaces around the texts are not kept`() {
        assertTrue(egg.canSave)
        assertFalse(egg.copy(name = " ").canSave)
        val typed = rash.copy(name = " Nappy rash ", note = " Air it ", cream = " Zinc ", creamWhen = " At night ")
        assertEquals(
            rash.copy(note = "Air it", cream = "Zinc", creamWhen = "At night"),
            typed.tidied(),
        )
    }
}
