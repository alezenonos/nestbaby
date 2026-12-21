package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class EntryTest {
    private val at = LocalDateTime.of(2026, 12, 18, 15, 40)

    @Test
    fun `a bottle shows its amount and its milk`() {
        val entry = Entry.Bottle(at, by = "You", millilitres = 70, milk = Milk.FORMULA)
        assertEquals("Bottle · 70 ml", entry.title)
        assertEquals("Formula", entry.detail)
    }

    @Test
    fun `a bottle of expressed milk says so`() {
        val entry = Entry.Bottle(at, by = "You", millilitres = 90, milk = Milk.EXPRESSED)
        assertEquals("Expressed milk", entry.detail)
    }

    @Test
    fun `a formula bottle names its brand and variation`() {
        val goat = Entry.Bottle(at, "You", 120, Milk.FORMULA, brand = "Kendamil", variation = "Goat")
        assertEquals("Formula · Kendamil Goat", goat.detail)
        val brandOnly = Entry.Bottle(at, "You", 120, Milk.FORMULA, brand = "Kendamil")
        assertEquals("Formula · Kendamil", brandOnly.detail)
        assertEquals("Formula · Kendamil Goat · Sleepy", goat.copy(note = "Sleepy").detail)
    }

    @Test
    fun `a note follows the detail`() {
        val entry = Entry.Bottle(at, by = "You", millilitres = 90, milk = Milk.FORMULA, note = "Sleepy")
        assertEquals("Formula · Sleepy", entry.detail)
    }

    @Test
    fun `a nappy shows its kind and whether there was a rash`() {
        assertEquals("Nappy · wet", Entry.Nappy(at, "Sam", NappyKind.WET, rash = false).title)
        assertEquals("No rash", Entry.Nappy(at, "Sam", NappyKind.WET, rash = false).detail)
        assertEquals("Rash", Entry.Nappy(at, "Sam", NappyKind.BOTH, rash = true).detail)
        assertEquals("Nappy · wet and dirty", Entry.Nappy(at, "Sam", NappyKind.BOTH, rash = true).title)
    }

    @Test
    fun `a breastfeed shows its side and length`() {
        val entry = Entry.Breastfeed(at, "You", Side.LEFT, minutes = 14)
        assertEquals("Breastfeed · left", entry.title)
        assertEquals("14 min", entry.detail)
    }

    @Test
    fun `health entries show what was given or measured`() {
        assertEquals("Medicine · Paracetamol", Entry.Medicine(at, "You", "Paracetamol", "2.5", DoseUnit.ML).title)
        assertEquals("2.5 ml", Entry.Medicine(at, "You", "Paracetamol", "2.5", DoseUnit.ML).detail)
        assertEquals("0.125 drops", Entry.Medicine(at, "You", "Drops A", "0.125", DoseUnit.DROPS).detail)
        assertEquals("Temperature", Entry.Temperature(at, "You", 379).title)
        assertEquals("37.9 °C", Entry.Temperature(at, "You", 379).detail)
        assertEquals("37.0 °C", Entry.Temperature(at, "You", 370).detail)
        assertEquals("Vaccine", Entry.Vaccine(at, "You", "MMR").title)
        assertEquals("MMR", Entry.Vaccine(at, "You", "MMR").detail)
    }

    @Test
    fun `solids show the food and its weight`() {
        val entry = Entry.Solids(at, "Sam", "Pear purée", grams = 20)
        assertEquals("Solids", entry.title)
        assertEquals("Pear purée · 20 g", entry.detail)
    }

    @Test
    fun `entries fall into the tracker's categories`() {
        assertEquals(Category.FEED, Entry.Bottle(at, "You", 70, Milk.FORMULA).category)
        assertEquals(Category.FEED, Entry.Breastfeed(at, "You", Side.RIGHT, 5).category)
        assertEquals(Category.FEED, Entry.Solids(at, "You", "Pear", 10).category)
        assertEquals(Category.NAPPY, Entry.Nappy(at, "You", NappyKind.DRY, rash = false).category)
        assertEquals(Category.HEALTH, Entry.Medicine(at, "You", "x", "1", DoseUnit.MG).category)
        assertEquals(Category.HEALTH, Entry.Temperature(at, "You", 370).category)
        assertEquals(Category.HEALTH, Entry.Vaccine(at, "You", "MMR").category)
    }

    @Test
    fun `medicine units come in the design's order`() {
        assertEquals(listOf("ml", "mg", "drops", "sachet", "tablet"), DoseUnit.entries.map { it.label })
    }

    @Test
    fun `C3 a medicine's one-line summary names the medicine with its dose`() {
        assertEquals("Paracetamol 2.5 ml", Entry.Medicine(at, "You", "Paracetamol", "2.5", DoseUnit.ML).brief)
        assertEquals("37.9 °C", Entry.Temperature(at, "You", 379).brief)
    }

    @Test
    fun `a guest changes only what they logged, a parent anything`() {
        val own = Entry.Vaccine(at, "You", "MMR")
        val theirs = Entry.Vaccine(at, "Family", "MMR")
        assertEquals(true, own.changeableBy(guest = true))
        assertEquals(false, theirs.changeableBy(guest = true))
        assertEquals(true, own.changeableBy(guest = false))
        assertEquals(true, theirs.changeableBy(guest = false))
    }

    @Test
    fun `an entry says who logged it`() {
        assertEquals(listOf("Logged by Sam"), Entry.Vaccine(at, "Sam", "MMR").authorLines())
    }

    @Test
    fun `a changed entry also says who last changed it`() {
        val changed = Entry.Vaccine(at, "Sam", "MMR").changed(by = "You")
        assertEquals(listOf("Logged by Sam", "Last changed by You"), changed.authorLines())
    }

    @Test
    fun `a changed growth entry keeps its measurements`() {
        val changed = Entry.Growth(at, "Sam", grams = 5200).changed(by = "You")
        assertEquals(Entry.Growth(at, "Sam", grams = 5200, id = changed.id, changedBy = "You"), changed)
    }

    @Test
    fun `an entry changed only by whoever logged it does not repeat their name`() {
        val own = Entry.Vaccine(at, "You", "MMR").changed(by = "You")
        assertEquals(listOf("Logged by You"), own.authorLines())
    }
}
