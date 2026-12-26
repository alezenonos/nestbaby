package com.alezenonos.nestbaby.feeding

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Milk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

// Expected values follow the approved design (docs/superpowers/specs/2026-12-26-milk-and-food-search-design.md).
class BottleMilkTest {
    private val noon = LocalDateTime.of(2026, 12, 26, 12, 0)

    /** Bottles of these milks, the first one newest. */
    private fun bottles(vararg milks: BottleMilk) =
        Logbook(
            milks.mapIndexed { i, held ->
                val at = noon.minusHours(i.toLong())
                Entry.Bottle(at, "You", 120, held.milk, brand = held.brand, variation = held.variation)
            },
        )

    private fun formula(
        brand: String,
        variation: String = "",
    ) = BottleMilk(Milk.FORMULA, brand, variation)

    @Test
    fun `a milk goes by its whole name`() {
        assertEquals("Kendamil Goat", formula("Kendamil", "Goat").name)
        assertEquals("Similac", formula("Similac").name)
        assertEquals("Formula, no brand", formula("").name)
        assertEquals("Expressed milk", BottleMilk(Milk.EXPRESSED).name)
    }

    @Test
    fun `the list starts with the milks that have no brand, then every brand with its variations`() {
        val names = listedMilks().map { it.name }
        val plain = listOf("Expressed milk", "Cow's milk", "Goat's milk", "Oat drink", "Formula, no brand")
        assertEquals(plain + "Almiron Standard", names.take(6))
        assertTrue(names.containsAll(listOf("Kendamil Organic", "Holle Bio Goat", "Similac", "Töpfer Bio")))
        assertFalse("Kendamil" in names)
        assertEquals(names.size, names.distinctBy { it.words() }.size)
    }

    @Test
    fun `a milk is found by its brand's and its own other names`() {
        fun found(query: String) = milkChoices(query, emptyList()).map { it.name }
        assertEquals(listOf("Kendamil Organic"), found("kendalim organic"))
        assertEquals(listOf("Frisolac Comfort"), found("nounou comfort"))
        assertEquals("Cow & Gate Standard", found("cow and gate").first())
        assertEquals(listOf("Expressed milk"), found("breast milk"))
        assertEquals(listOf("Expressed milk"), found("pumped"))
        assertEquals(listOf("Cow's milk"), found("whole milk"))
        assertEquals("Goat's milk", found("goat").first())
        assertEquals("Oat drink", found("oat milk").first())
    }

    @Test
    fun `the family's milks come newest first, each once, before the others`() {
        val expressed = BottleMilk(Milk.EXPRESSED)
        val goat = formula("Kendamil", "Goat")
        val used = bottles(formula("My milk"), expressed, goat, formula("my milk"), expressed).milksUsed()
        assertEquals(listOf("My milk", "Expressed milk", "Kendamil Goat"), used.map { it.name })
        val choices = milkChoices("", used)
        assertEquals(used, choices.take(3))
        assertEquals(1, choices.count { it.name == "Kendamil Goat" })
    }

    // An import keeps the whole name as the brand; it is the same milk as the listed brand and variation.
    @Test
    fun `a whole name kept as the brand is the listed milk`() {
        val used = bottles(formula("kendamil organic"), formula("Kendamil", "Organic")).milksUsed()
        assertEquals(listOf(formula("Kendamil", "Organic")), used.map { it.copy(aliases = emptyList()) })
    }

    @Test
    fun `a milk that is not in the list can be added, one that is there under any spelling of its signs cannot`() {
        val used = listOf(formula("My milk"))
        assertEquals(formula("Nuckies"), addableMilk(" Nuckies ", used))
        assertNull(addableMilk("my MILK", used))
        listOf("cows milk", "cow milk", "goat milk", "Breast milk", "oat milk")
            .forEach { assertNull(addableMilk(it, used), it) }
        listOf("NouNou Comfort", "nounou", "Frisolac Comfort").forEach { assertNull(addableMilk(it, used), it) }
        assertNull(addableMilk("N", used))
        assertNull(addableMilk(" -- ", used))
    }

    @Test
    fun `an added milk that starts with a listed brand is kept as that brand and the rest`() {
        assertEquals(formula("Kendamil", "Gold Plus"), addableMilk("kendamil  Gold Plus", emptyList()))
        assertEquals(formula("Cow & Gate", "Goat"), addableMilk("Cow & gate Goat", emptyList()))
        assertEquals(formula("Cow & Gate", "Goat"), addableMilk("cow and gate Goat", emptyList()))
        assertEquals(formula("S-26", "Comfort"), addableMilk("S26 Comfort", emptyList()))
        assertEquals(formula("S-26", "Comfort"), addableMilk("s 26 Comfort", emptyList()))
        assertEquals(formula("Kendamil"), addableMilk("Kendamil", emptyList()))
        assertEquals(formula("Kendamilk Gold"), addableMilk("Kendamilk Gold", emptyList()))
    }
}
