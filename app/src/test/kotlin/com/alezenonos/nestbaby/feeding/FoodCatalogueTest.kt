package com.alezenonos.nestbaby.feeding

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FoodCatalogueTest {
    private val allOptions =
        FoodCatalogue.milks + FoodCatalogue.formulaTypes + FoodCatalogue.formulaBrands +
            FoodCatalogue.solids.values.flatten()

    @Test
    fun `every option id is unique across the catalogue`() {
        val ids = allOptions.map { it.id }
        val duplicates = ids.groupBy { it }.filter { it.value.size > 1 }.keys
        assertEquals(ids.size, ids.toSet().size, "duplicate ids: $duplicates")
    }

    @Test
    fun `option ids are lower snake case so stored entries stay stable`() {
        allOptions.forEach { assertTrue(it.id.matches(Regex("[a-z][a-z0-9_]*")), "bad id: ${it.id}") }
    }

    @Test
    fun `option names are unique within each list`() {
        val lists =
            listOf(FoodCatalogue.milks, FoodCatalogue.formulaTypes, FoodCatalogue.formulaBrands) +
                FoodCatalogue.solids.values
        lists.forEach { list ->
            val names = list.map { it.name.lowercase() }
            assertEquals(names.size, names.toSet().size, "duplicate names in $names")
        }
    }

    @Test
    fun `every solid food group has foods and is listed in display order`() {
        assertEquals(FoodGroup.entries.toList(), FoodCatalogue.solids.keys.toList())
        FoodCatalogue.solids.forEach { (group, foods) -> assertTrue(foods.isNotEmpty(), "$group is empty") }
    }

    @Test
    fun `milk covers expressed breast milk, formula and cow's milk`() {
        assertEquals(
            listOf("expressed_breast_milk", "formula", "cows_milk"),
            FoodCatalogue.milks.map { it.id },
        )
    }

    @Test
    fun `formula types and brands include the common EU and UK options`() {
        val types = FoodCatalogue.formulaTypes.map { it.id }
        listOf("first_infant_milk", "follow_on_milk", "anti_reflux", "goats_milk_formula", "soya_formula")
            .forEach { assertTrue(it in types, "missing type $it") }
        val brands = FoodCatalogue.formulaBrands.map { it.name }
        listOf("Almiron", "Aptamil", "NAN", "Frezylac", "Kendamil")
            .forEach { assertTrue(it in brands, "missing brand $it") }
    }

    @Test
    fun `solids include Cypriot and Greek baby foods`() {
        val ids =
            FoodCatalogue.solids.values
                .flatten()
                .map { it.id }
        listOf("trahanas", "avgolemono", "fakes", "fasolada", "pourgouri", "anari", "kolokasi", "frutokrema")
            .forEach { assertTrue(it in ids, "missing $it") }
    }

    @Test
    fun `honey is not offered`() {
        assertFalse(allOptions.any { "honey" in it.name.lowercase() || "honey" in it.id })
    }

    @Test
    fun `a blank query returns every option in order`() {
        val vegetables = FoodCatalogue.solids.getValue(FoodGroup.VEGETABLES)
        assertEquals(vegetables, vegetables.search("  "))
    }

    @Test
    fun `search ignores case and surrounding spaces`() {
        val result =
            FoodCatalogue.solids.values
                .flatten()
                .search("  CARROT ")
        assertEquals(listOf("carrot"), result.map { it.id })
    }

    @Test
    fun `search finds a food by its Greek name in Latin letters`() {
        val result =
            FoodCatalogue.solids.values
                .flatten()
                .search("kolokasi")
        assertEquals(listOf("kolokasi"), result.map { it.id })
        assertEquals("Taro (kolokasi)", result.single().name)
    }

    @Test
    fun `search matches an alias that is not part of the name`() {
        val result =
            FoodCatalogue.solids.values
                .flatten()
                .search("courgette")
        assertTrue(result.any { it.id == "courgette" })
        assertTrue(
            FoodCatalogue.solids.values
                .flatten()
                .search("zucchini")
                .any { it.id == "courgette" },
        )
    }

    @Test
    fun `search ignores Greek accents in aliases`() {
        val options = listOf(FoodOption("x", "Lemon soup", listOf("Αυγολέμονο")))
        assertEquals(options, options.search("αυγολεμονο"))
    }

    @Test
    fun `search returns nothing when nothing matches`() {
        assertTrue(FoodCatalogue.formulaBrands.search("pizza").isEmpty())
    }
}
