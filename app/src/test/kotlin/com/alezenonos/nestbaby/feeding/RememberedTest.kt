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

    private fun formula(
        h: Long,
        brand: String,
        variation: String = "",
    ) = Entry.Bottle(hoursAgo(h), "You", 120, Milk.FORMULA, brand = brand, variation = variation)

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

    @Test
    fun `brands used come from formula bottles only, newest first`() {
        val book =
            Logbook(
                listOf(
                    formula(4, "Kendamil", "Goat"),
                    formula(1, "Nactalia", "Gold"),
                    formula(2, "kendamil"),
                    Entry.Bottle(hoursAgo(3), "You", 90, Milk.EXPRESSED),
                    Entry.Bottle(hoursAgo(5), "You", 90, Milk.FORMULA),
                ),
            )
        assertEquals(listOf("Nactalia", "kendamil"), book.brandsUsed())
    }

    @Test
    fun `variations used are the ones logged with that brand`() {
        val book =
            Logbook(
                listOf(
                    formula(1, "Kendamil", "Organic"),
                    formula(2, "KENDAMIL", "Goat"),
                    formula(3, "Nactalia", "Gold"),
                    formula(4, "Kendamil"),
                    formula(5, "Kendamil", "goat"),
                ),
            )
        assertEquals(listOf("Organic", "Goat"), book.variationsUsed("kendamil"))
        assertEquals(emptyList<String>(), book.variationsUsed("Aptamil"))
    }

    @Test
    fun `the last formula is the newest bottle that named a brand`() {
        val book =
            Logbook(
                listOf(
                    formula(3, "Kendamil", "Goat"),
                    Entry.Bottle(hoursAgo(1), "You", 90, Milk.EXPRESSED),
                    Entry.Bottle(hoursAgo(2), "You", 90, Milk.FORMULA),
                ),
            )
        assertEquals("Kendamil" to "Goat", book.lastFormula())
        assertNull(Logbook(emptyList()).lastFormula())
    }

    @Test
    fun `suggestions put what was typed before first, then the list, each once`() {
        val list = listOf(FoodOption("a", "Banana"), FoodOption("b", "Pear"), FoodOption("c", "Peach"))
        assertEquals(listOf("Pea mash", "banana", "Pear", "Peach"), suggest("", listOf("Pea mash", "banana"), list, 6))
    }

    @Test
    fun `suggestions follow the query in both lists, ignoring case and accents`() {
        val pear = FoodOption("b", "Pear", listOf("αχλάδι"))
        val list = listOf(FoodOption("a", "Banana"), pear, FoodOption("c", "Peach"))
        assertEquals(listOf("Pea mash", "Pear", "Peach"), suggest(" PEA", listOf("Pea mash", "Koupepia"), list, 6))
        assertEquals(listOf("Pear"), suggest("αχλαδι", listOf("Pea mash"), list, 6))
        assertEquals(listOf("Pea mash", "Pear"), suggest("pea", listOf("Pea mash"), list, 2))
    }

    @Test
    fun `once a suggestion is picked the others still show, so the pick can change`() {
        val list = listOf(FoodOption("a", "Classic"), FoodOption("b", "Organic"), FoodOption("c", "Goat"))
        assertEquals(listOf("Goat", "Classic", "Organic"), suggest("goat", emptyList(), list, 6))
        assertEquals(listOf("Pea mash", "Classic", "Organic", "Goat"), suggest("Pea mash", listOf("Pea mash"), list, 6))
    }

    @Test
    fun `a pick and the longer names it starts stay ahead of the rest, within the limit`() {
        val list = listOf("Almiron", "Aptamil", "Bonya", "NAN", "NANNYcare", "SMA").map { FoodOption(it, it) }
        assertEquals(listOf("NAN", "NANNYcare", "Almiron"), suggest("nan", emptyList(), list, 3))
        assertEquals(listOf("SMA", "Almiron"), suggest("SMA", emptyList(), list, 2))
    }

    // Owner, 2026-12-20 (issue #50): when the brand changes to a different brand, by chip or by typing, the
    // variation goes blank; it stays only while the brand is the same, whatever its case or accents.
    @Test
    fun `a different brand blanks the variation, typed or picked`() {
        assertEquals("", variationFor("Kendamil", "Aptamil", "Advanced"))
        assertEquals("", variationFor("Aptami", "Aptamil", "Advanced"))
        assertEquals("", variationFor("", "Aptamil", "Advanced"))
    }

    @Test
    fun `the same brand keeps the variation, whatever its case`() {
        assertEquals("Advanced", variationFor("aptamil", "Aptamil", "Advanced"))
        assertEquals("Advanced", variationFor(" Aptamil ", "Aptamil", "Advanced"))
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
}
