package com.alezenonos.nestbaby.feeding

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Milk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

// Expected values follow the approved design: what a parent typed comes back from past entries, newest
// first, each once, before the built-in list.
class RememberedTest {
    private val noon = LocalDateTime.of(2026, 12, 19, 12, 0)

    private fun hoursAgo(h: Long) = noon.minusHours(h)

    @Test
    fun `foods used come newest first, each once whatever its case`() {
        val book =
            Logbook(
                listOf(
                    Entry.Solids(hoursAgo(5), "You", "Koupepia", 20),
                    Entry.Solids(hoursAgo(1), "Sam", "Pea mash", 30),
                    Entry.Solids(hoursAgo(3), "You", "koupepia ", 25),
                    Entry.Bottle(hoursAgo(2), "You", 90, Milk.EXPRESSED),
                ),
            )
        assertEquals(listOf("Pea mash", "koupepia"), book.foodsUsed())
    }

    // Quick buttons design (2026-12-25): a meal holds several foods, kept as one text separated by commas,
    // as imported meals already are.
    @Test
    fun `a meal's foods come back one by one, newest first`() {
        val book =
            Logbook(
                listOf(
                    Entry.Solids(hoursAgo(1), "Sam", "Egg, Yogurt"),
                    Entry.Solids(hoursAgo(4), "You", "Potato,egg , Carrot"),
                ),
            )
        assertEquals(listOf("Egg", "Yogurt", "Potato", "Carrot"), book.foodsUsed())
    }

    @Test
    fun `the foods in a text are its names between commas, each once`() {
        assertEquals(listOf("Egg", "Yogurt"), foodsIn(" Egg, Yogurt ,, EGG"))
        assertEquals(emptyList<String>(), foodsIn(""))
    }

    @Test
    fun `tapped foods and one still being typed are saved together, each once`() {
        assertEquals("Egg, Yogurt", foodText(listOf("Egg", "Yogurt"), ""))
        assertEquals("Egg, Pea mash", foodText(listOf("Egg"), " Pea mash "))
        assertEquals("Egg", foodText(listOf("Egg"), "egg"))
        assertEquals("", foodText(emptyList(), "  "))
    }

    @Test
    fun `tapping a food adds it, and tapping it again takes it away`() {
        assertEquals(listOf("Egg", "Yogurt"), listOf("Egg").toggled("Yogurt"))
        assertEquals(listOf("Yogurt"), listOf("Egg", "Yogurt").toggled("egg"))
    }

    @Test
    fun `picked foods stay on offer while another is searched for`() {
        val list = listOf(FoodOption("a", "Banana"), FoodOption("b", "Pear"))
        val used = listOf("Egg", "Yogurt")
        assertEquals(listOf("Egg", "Pear"), foodChoices(listOf("Egg"), "pea", used, list, 6))
        assertEquals(listOf("Egg", "Yogurt", "Banana"), foodChoices(listOf("yogurt"), "", used, list, 3))
        assertEquals(listOf("Pear", "Egg", "Yogurt"), foodChoices(listOf("Pear"), "", used, list, 2))
    }

    @Test
    fun `a comma inside a number does not split a food`() {
        assertEquals(listOf("Yogurt 1,5 spoons", "Egg"), foodsIn("Yogurt 1,5 spoons,Egg"))
        assertEquals(listOf("Stage 2", "Egg"), foodsIn("Stage 2, Egg"))
        assertEquals(listOf("Egg", "2 figs"), foodsIn("Egg,2 figs"))
    }

    @Test
    fun `a meal whose foods were not touched keeps its text`() {
        assertEquals("Egg,Yogurt", foodText(listOf("Egg", "Yogurt"), " ", before = "Egg,Yogurt"))
        assertEquals("Egg", foodText(listOf("Egg"), "", before = "Egg,Yogurt"))
        assertEquals("Egg, Yogurt, Fig", foodText(listOf("Egg", "Yogurt"), "Fig", before = "Egg,Yogurt"))
    }

    @Test
    fun `tapping the food searched for clears the search, and tapping another keeps what was typed`() {
        val list = listOf(FoodOption("b", "Pear", listOf("αχλάδι")), FoodOption("c", "Egg"))
        assertEquals("", typedAfter("Pear", "pea", list))
        assertEquals("", typedAfter("Pear", "αχλαδι", list))
        assertEquals("", typedAfter("Pea mash", "PEA", list))
        assertEquals("Banana", typedAfter("Egg", "Banana", list))
    }

    // From here on: the approved design of 2026-12-26 (2026-12-26-milk-and-food-search-design.md).
    private val list =
        listOf(
            FoodOption("a", "Banana"),
            FoodOption("b", "Broccoli"),
            FoodOption("c", "Courgette", listOf("zucchini")),
            FoodOption("d", "Lentils (fakes)"),
        )

    @Test
    fun `foods used come first, each once, and forgive a wrong letter too`() {
        val used = listOf("Pea mash", "banana")
        val all = listOf("Pea mash", "banana", "Broccoli", "Courgette", "Lentils (fakes)")
        assertEquals(all, foodChoices(emptyList(), "", used, list, 6))
        assertEquals(listOf("Pea mash", "banana"), foodChoices(emptyList(), "", used, list, 2))
        assertEquals(listOf("Broccoli"), foodChoices(emptyList(), "brocoli", used, list, 6))
        assertEquals(listOf("Pea mash"), foodChoices(emptyList(), "pea mush", used, list, 6))
        assertEquals(listOf("courgette"), foodChoices(emptyList(), "zuchini", listOf("courgette"), list, 6))
    }

    @Test
    fun `once a whole name is typed the other foods still show after it`() {
        val all = listOf("Broccoli", "Banana", "Courgette", "Lentils (fakes)")
        assertEquals(all, foodChoices(emptyList(), "broccoli", emptyList(), list, 6))
    }

    @Test
    fun `tapping a food found by a misspelling clears the search`() {
        assertEquals("", typedAfter("Broccoli", "brocoli", list))
        assertEquals("", typedAfter("Rizalevro", "rizolevro", list))
        assertEquals("brocoli", typedAfter("Banana", "brocoli", list))
    }

    @Test
    fun `a food can be added when no such name is there yet`() {
        assertEquals("Fig jam", newFood(" Fig jam ", emptyList(), list))
        assertEquals("brocoli", newFood("brocoli", emptyList(), list))
        assertNull(newFood("BANANA", emptyList(), list))
        assertNull(newFood("zucchini", emptyList(), list))
        assertNull(newFood("fig  JAM", listOf("Fig jam"), list))
        assertNull(newFood("F", emptyList(), list))
        assertEquals("Fi", newFood("Fi", emptyList(), list))
    }

    @Test
    fun `several foods typed at once are not one new food`() {
        assertNull(newFood("Fig jam, Pea mash", emptyList(), list))
        assertNull(newFood("", emptyList(), list))
    }

    @Test
    fun `a typed food near one already there is asked about`() {
        fun close(
            typed: String,
            kept: List<String> = emptyList(),
        ) = closeFood(typed, kept, listOf("Pea mash", "Banan bread"), list)
        assertEquals("brocoli" to "Broccoli", close("brocoli"))
        assertEquals("pea mush" to "Pea mash", close("pea mush"))
        assertEquals("Zucchini" to "Courgette", close("Zucchini"))
        assertEquals("lentils" to "Lentils (fakes)", close("lentils"))
        assertEquals("fakes" to "Lentils (fakes)", close("fakes"))
        assertEquals("brocoli" to "Broccoli", close("Banana, brocoli, bananna"))
        assertEquals("bananna" to "Banana", close("Banana, brocoli, bananna", kept = listOf("Brocoli")))
        assertNull(close("brocoli", kept = listOf("brocoli")))
        assertNull(close("banana"))
        assertNull(close("Fig jam"))
        assertNull(close(""))
    }

    @Test
    fun `the nearest name is the one asked about`() {
        val near = listOf(FoodOption("a", "Tomatillo"), FoodOption("b", "Tomatina"))
        assertEquals("tomatino" to "Tomatina", closeFood("tomatino", emptyList(), emptyList(), near))
    }

    @Test
    fun `a yes puts the right name in place of the typed one`() {
        assertEquals("Banana, Broccoli", corrected("Banana,brocoli", "brocoli", "Broccoli"))
    }
}
