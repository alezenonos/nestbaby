package com.alezenonos.nestbaby.feeding

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.FoodMark
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Taste
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

// Expected values follow the approved plan of 2026-12-25: every food can be marked, "first time logged" comes from
// the family's own log, and only a newly noted reaction to a food not on the allergies yet is asked about.
class FoodMarksTest {
    private val noon = LocalDateTime.of(2026, 12, 18, 12, 0)
    private val loved = FoodMark("Egg", Taste.LOVED)

    @Test
    fun `a food's mark is found whatever the case, and is empty until there is one`() {
        assertEquals(loved, listOf(loved).of("egg"))
        assertEquals(FoodMark("Pear"), listOf(loved).of("Pear"))
    }

    @Test
    fun `a new mark takes the place of the food's old one`() {
        val pear = FoodMark("Pear", Taste.OK)
        val changed = FoodMark("egg", Taste.NOT_KEEN)
        assertEquals(listOf(pear, changed), listOf(loved, pear).with(changed))
    }

    @Test
    fun `a meal keeps only what was marked, for the foods it still has, in their order`() {
        val marks = listOf(FoodMark("egg", reaction = " Red cheeks "), FoodMark("Pear"), FoodMark("Yogurt", Taste.OK))
        val kept = listOf(FoodMark("Yogurt", Taste.OK), FoodMark("Egg", reaction = "Red cheeks"))
        assertEquals(kept, marks.forMeal("Yogurt, Egg"))
        assertEquals(emptyList<FoodMark>(), marks.forMeal("Pear"))
    }

    @Test
    fun `a food is logged for the first time when no earlier meal has it`() {
        val first = Entry.Solids(noon, "Sam", "Egg, Yogurt")
        val later = Entry.Solids(noon.plusDays(1), "You", "egg")
        val book = Logbook(listOf(first, later, Entry.Vaccine(noon, "You", "Pear")))
        assertTrue(book.foodsBefore(noon.plusDays(2)).hasFood("Egg"))
        assertFalse(book.foodsBefore(noon.plusDays(2)).hasFood("Pear"))
        // The meal being edited does not count against itself, and a later one says nothing about it.
        assertEquals(emptyList<String>(), book.foodsBefore(noon, except = first.id))
        assertEquals(emptyList<String>(), book.foodsBefore(noon.minusMinutes(1)))
        assertEquals(listOf("Egg", "Yogurt"), book.foodsBefore(noon))
    }

    private fun meal(vararg marks: FoodMark) = Entry.Solids(noon, "You", "Egg, Pear", marks = marks.toList())

    @Test
    fun `only a reaction noted just now is asked about`() {
        val reacted = FoodMark("Egg", reaction = "")
        assertEquals(listOf("Egg"), meal(reacted, FoodMark("Pear", Taste.NOT_KEEN)).newReactions(null, emptyList()))
        assertEquals(listOf("Egg"), meal(reacted).newReactions(meal(loved), emptyList()))
        val more = FoodMark("Egg", Taste.OK, "Red cheeks")
        assertEquals(emptyList<String>(), meal(more).newReactions(meal(reacted), emptyList()))
        val both = meal(more, FoodMark("Pear", reaction = ""))
        assertEquals(listOf("Pear"), both.newReactions(meal(reacted), emptyList()))
    }

    @Test
    fun `a food already on the allergies is not asked about`() {
        assertEquals(emptyList<String>(), meal(FoodMark("Egg", reaction = "")).newReactions(null, listOf("egg")))
    }
}
