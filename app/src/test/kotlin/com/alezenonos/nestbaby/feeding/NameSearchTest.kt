package com.alezenonos.nestbaby.feeding

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

// Expected values follow the approved design (docs/superpowers/specs/2026-12-26-milk-and-food-search-design.md).
class NameSearchTest {
    private val milks =
        listOf(
            "Aptamil Standard",
            "Aptamil Hungry",
            "Kendamil Classic",
            "Kendamil Organic",
            "Kendamil Goat",
            "NAN Bio+",
            "S-26 Gold",
        )

    private fun find(
        query: String,
        used: List<String> = emptyList(),
        listed: List<String> = milks,
    ) = findNames(query, used, listed) { listOf(it) }

    @Test
    fun `a whole name is found over brand and variation, with letters wrong or the end missing`() {
        assertEquals(listOf("Kendamil Organic"), find("Kendamil Organic"))
        assertEquals(listOf("Kendamil Organic"), find("kendalim organic"))
        assertEquals(listOf("Kendamil Organic"), find(" kendamil  org"))
        assertEquals(listOf("Kendamil Organic"), find("organic kendamil"))
        assertEquals(listOf("Aptamil Standard", "Aptamil Hungry"), find("aptamyl"))
    }

    @Test
    fun `every word typed has to be found`() {
        assertEquals(emptyList<String>(), find("kendamil banana"))
        assertEquals(emptyList<String>(), find("nuckies"))
    }

    @Test
    fun `one letter may be wrong from four letters, two from six, none below`() {
        val list = listOf("Pea", "Kiwi", "Mango", "Halloumi")
        assertEquals(listOf("Kiwi"), find("kiwo", listed = list))
        assertEquals(emptyList<String>(), find("kawo", listed = list))
        assertEquals(emptyList<String>(), find("pia", listed = list))
        assertEquals(listOf("Mango"), find("mungo", listed = list))
        assertEquals(emptyList<String>(), find("mungu", listed = list))
        assertEquals(listOf("Halloumi"), find("halumi", listed = list))
        assertEquals(emptyList<String>(), find("hulumy", listed = list))
    }

    @Test
    fun `a misspelled start of a longer word is found`() {
        assertEquals(listOf("Strawberries"), find("strewb", listed = listOf("Strawberries", "Raspberries")))
    }

    @Test
    fun `three letters are found inside a word, two only at its start`() {
        val list = listOf("Pineapple", "Apple", "Papaya")
        assertEquals(listOf("Apple", "Pineapple"), find("app", listed = list))
        assertEquals(listOf("Apple"), find("ap", listed = list))
    }

    @Test
    fun `the nearest spelling comes first, then the family's own, then the list's order`() {
        assertEquals(listOf("Pear", "Peach"), find("pea", listed = listOf("Pear", "Peach")))
        assertEquals(listOf("Pea mash", "Pear", "Peach"), find("pea", listOf("Pea mash"), listOf("Pear", "Peach")))
        assertEquals(listOf("Tomatini", "Tomatillo"), find("tomatino", listed = listOf("Tomatillo", "Tomatini")))
    }

    @Test
    fun `names near in spelling are left out once a listed one is spelled as typed`() {
        val list = listOf("Carob syrup", "Carrot")
        assertEquals(listOf("Carrot"), find("carrot", listed = list))
        assertEquals(listOf("Carob syrup", "Carrot"), find("carrob", listed = list))
        assertEquals(listOf("Strawberries"), find("berries", listed = listOf("Cherries", "Strawberries")))
    }

    @Test
    fun `a misspelled name of the family's own does not hide the right one`() {
        val own = "Kendalim Organic"
        assertEquals(listOf(own, "Kendamil Organic"), find("kendalim organic", listOf(own)))
    }

    @Test
    fun `no name shows twice, and a blank search shows them all`() {
        val listed = listOf("Kendamil Classic", "Kendamil Goat")
        assertEquals(listOf("kendamil goat", "Kendamil Classic"), find("", listOf("kendamil goat"), listed))
        assertEquals(milks, find(" . "))
    }

    @Test
    fun `a name typed without its spaces is found, from its start`() {
        assertEquals(listOf("Kendamil Organic"), find("KendamilOrganic"))
        assertEquals(listOf("Kendamil Organic"), find("kendamilorg"))
        assertEquals(listOf("NAN Bio+"), find("nanbio"))
        assertEquals(emptyList<String>(), find("milorg"))
    }

    @Test
    fun `accents and signs do not matter`() {
        assertEquals(listOf("S-26 Gold"), find("s26"))
        assertEquals(listOf("NAN Bio+"), find("nan bio"))
        assertEquals(listOf("Töpfer Bio"), find("topfer", listed = listOf("Töpfer Bio")))
        assertTrue(sameName("Cow's milk", " cows  MILK"))
        assertTrue(sameName("Lentils (fakes)", "lentils fakes"))
        assertTrue(sameName("S-26", "S 26") && sameName("S-26", "s26"))
        assertTrue(sameName("Cow & Gate", "cow and gate"))
        assertFalse(sameName("Kendamil Goat", "Kendamil"))
    }

    @Test
    fun `a name is found with a hyphen, a space or nothing between its parts`() {
        val list = listOf("NAN Lactose Free", "SMA Lactose-free", "S-26 Gold", "Rice cakes", "Cow & Gate Comfort")
        assertEquals(listOf("NAN Lactose Free"), find("nan lactose-free", listed = list))
        assertEquals(listOf("SMA Lactose-free"), find("sma lactosefree", listed = list))
        assertEquals(listOf("SMA Lactose-free"), find("sma lactose free", listed = list))
        assertEquals(listOf("S-26 Gold"), find("S 26 gold", listed = list))
        assertEquals(listOf("Rice cakes"), find("rice-cake", listed = list))
        assertEquals(listOf("Cow & Gate Comfort"), find("cow and gate", listed = list))
    }
}
