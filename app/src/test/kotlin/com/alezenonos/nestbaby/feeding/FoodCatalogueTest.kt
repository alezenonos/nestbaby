package com.alezenonos.nestbaby.feeding

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FoodCatalogueTest {
    private val allOptions =
        FoodCatalogue.milks + FoodCatalogue.formulaTypes + FoodCatalogue.formulaBrands.map { it.option } +
            FoodCatalogue.formulaBrands.flatMap { it.variations } + FoodCatalogue.solids.values.flatten()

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
            listOf(FoodCatalogue.milks, FoodCatalogue.formulaTypes, FoodCatalogue.formulaBrands.map { it.option }) +
                FoodCatalogue.formulaBrands.map { it.variations } + FoodCatalogue.solids.values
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
        val brands = FoodCatalogue.formulaBrands.map { it.option.name }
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

    // The list the owner approved in the sketch of 2026-12-26.
    @Test
    fun `there are 123 foods, each under its own name`() {
        val names =
            FoodCatalogue.solids.values
                .flatten()
                .map { it.name }
        assertEquals(123, names.size)
        assertEquals(names.size, names.distinctBy { it.words() }.size)
        listOf("Porridge oats", "Halloumi", "Koupepia", "Pastitsio", "Salmon", "Peas", "Strawberries", "Yoghurt")
            .forEach { assertTrue(it in names, "missing $it") }
    }

    @Test
    fun `foods keep the ids they were released with`() {
        val ids = FoodCatalogue.solids.mapValues { (_, foods) -> foods.map { it.id } }
        assertTrue("strained_yoghurt" in ids.getValue(FoodGroup.PROTEIN_AND_DAIRY))
        val cereals = ids.getValue(FoodGroup.CEREALS_BREAD_AND_PASTA)
        assertTrue(cereals.containsAll(listOf("baby_rice_cereal", "milk_cereal", "frutokrema")))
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

    // Greek writes sigma as ς at the end of a word and σ elsewhere, so the two must match.
    @Test
    fun `search matches a half-typed capital Greek word ending in sigma`() {
        // "ΚΟΤΟΣ" is how "κοτόσουπα" (chicken soup) starts; lowercasing turns its last Σ into ς.
        val foods = FoodCatalogue.solids.values.flatten()
        assertEquals(listOf("chicken_soup"), foods.search("ΚΟΤΟΣ").map { it.id })
    }

    @Test
    fun `search matches a word typed with a middle sigma where Greek writes a final one`() {
        val foods = FoodCatalogue.solids.values.flatten()
        assertEquals(listOf("fakes"), foods.search("φακεσ").map { it.id })
    }

    @Test
    fun `search returns nothing when nothing matches`() {
        assertTrue(
            FoodCatalogue.formulaBrands
                .map { it.option }
                .search("pizza")
                .isEmpty(),
        )
    }

    // Expected brands and variations come from the 2026-12-19 and 2026-12-26 shop and pharmacy surveys the owner
    // approved (Greek and Cypriot pharmacy and supermarket listings, a February 2026 UK survey of formula on sale).
    @Test
    fun `formula brands cover the surveyed Cypriot, Greek and UK shelves`() {
        val brands = FoodCatalogue.formulaBrands.map { it.option.name }
        listOf(
            "Almiron",
            "Aptamil",
            "Babybio",
            "BEBA",
            "Bebivita",
            "Blemil",
            "Bonya",
            "Buona",
            "Capricare",
            "Cow & Gate",
            "Frezylac",
            "Frisolac",
            "Hero Baby",
            "HiPP",
            "Holle",
            "Humana",
            "Kabrita",
            "Kendamil",
            "Korres",
            "Lebenswert",
            "Lupilu",
            "Mamia",
            "Milumil",
            "Nactalia",
            "NAN",
            "NANNYcare",
            "Novalac",
            "Rontamil",
            "S-26",
            "Sanilac",
            "Similac",
            "SMA",
            "Töpfer",
        ).forEach { assertTrue(it in brands, "missing brand $it") }
        assertEquals(33, brands.size)
    }

    @Test
    fun `brands keep the ids they were released with`() {
        val ids = FoodCatalogue.formulaBrands.map { it.option.id }
        listOf(
            "brand_almiron",
            "brand_aptamil",
            "brand_cow_and_gate",
            "brand_frezylac",
            "brand_hipp",
            "brand_holle",
            "brand_humana",
            "brand_kabrita",
            "brand_kendamil",
            "brand_nan",
            "brand_novalac",
            "brand_similac",
            "brand_sma",
        ).forEach { assertTrue(it in ids, "missing id $it") }
    }

    @Test
    fun `a brand lists its variations`() {
        val kendamil = FoodCatalogue.variationsOf("Kendamil").map { it.name }
        assertEquals(listOf("Classic", "Organic", "Goat", "Comfort"), kendamil)
        assertEquals(listOf("Gold"), FoodCatalogue.variationsOf("nactalia").map { it.name })
        assertEquals(listOf("Bio", "Bio A2", "Bio Goat"), FoodCatalogue.variationsOf("Holle").map { it.name })
        assertTrue(FoodCatalogue.variationsOf("Similac").isEmpty())
        assertTrue(FoodCatalogue.variationsOf("Not a brand").isEmpty())
    }

    @Test
    fun `all but three brands come with variations`() {
        val brandOnly = FoodCatalogue.formulaBrands.filter { it.variations.isEmpty() }
        assertEquals(listOf("BEBA", "Bebivita", "Similac"), brandOnly.map { it.option.name })
    }

    @Test
    fun `a variation says what kind of formula it is`() {
        fun kinds(
            brand: String,
            variation: String,
        ) = FoodCatalogue.variationsOf(brand).single { it.name == variation }.kinds
        assertEquals(setOf("goats_milk_formula"), kinds("Kendamil", "Goat"))
        assertEquals(setOf("organic_formula", "goats_milk_formula"), kinds("Frezylac", "Platinum"))
        assertEquals(setOf("anti_reflux"), kinds("Aptamil", "Anti-reflux"))
        assertEquals(setOf("hungry_baby"), kinds("SMA", "Extra Hungry"))
        assertEquals(setOf("constipation"), kinds("Novalac", "IT"))
        assertEquals(setOf("organic_formula", "goats_milk_formula"), kinds("Babybio", "Caprea goat"))
        assertEquals(setOf("comfort_formula"), kinds("Hero Baby", "Nutrasense Comfort+"))
        assertEquals(emptySet<String>(), kinds("Nactalia", "Gold"))
    }

    @Test
    fun `every kind a variation names is a formula type`() {
        val types = FoodCatalogue.formulaTypes.map { it.id }.toSet()
        FoodCatalogue.formulaBrands.flatMap { it.variations }.forEach { variation ->
            assertTrue(types.containsAll(variation.kinds), "${variation.id} names an unknown kind ${variation.kinds}")
        }
    }

    @Test
    fun `a brand is found by its other names`() {
        val brands = FoodCatalogue.formulaBrands.map { it.option }
        assertEquals(listOf("Frisolac"), brands.search("nounou").map { it.name })
        assertEquals(listOf("Frisolac"), brands.search("Νουνού").map { it.name })
    }
}
