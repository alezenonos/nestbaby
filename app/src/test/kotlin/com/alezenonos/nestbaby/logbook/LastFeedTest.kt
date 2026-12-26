package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

// Expected values follow docs/superpowers/specs/2026-12-25-today-cards-design.md.
class LastFeedTest {
    private val today = LocalDate.of(2026, 12, 18)

    private fun at(
        hour: Int,
        minute: Int = 0,
    ) = today.atTime(hour, minute)

    private fun last(vararg entries: Entry) = Logbook(entries.toList()).lastFeed()

    private fun side(
        start: LocalDateTime,
        side: Side,
        end: LocalDateTime?,
    ) = Entry.Breastfeed(start, YOU, side, end?.let { minutesIn(Duration.between(start, it)) }, ended = end)

    private fun told(feed: LastFeed?) = listOf(feed?.at, feed?.amount, feed?.kind)

    @Test
    fun `a bottle tells its amount and its milk`() {
        val bottle = Entry.Bottle(at(13, 25), YOU, 200, Milk.FORMULA, brand = "Kendamil")
        val nappy = Entry.Nappy(at(14), YOU, NappyKind.WET, rash = false)
        assertEquals(listOf(at(13, 25), "200 ml", "Formula"), told(last(nappy, bottle)))
        assertEquals(bottle, last(nappy, bottle)?.first)
    }

    @Test
    fun `a bottle without an amount tells only its milk`() {
        val bottle = Entry.Bottle(at(13), YOU, 0, Milk.EXPRESSED)
        assertEquals(listOf(at(13), null, "Expressed milk"), told(last(bottle)))
    }

    // Issue 143: an import keeps a bottle of both milks as two entries of one feed.
    @Test
    fun `an imported bottle of both milks tells all of it`() {
        val milk = Entry.Bottle(at(12), YOU, 20, Milk.EXPRESSED, imported = true)
        val formula = Entry.Bottle(at(12), YOU, 90, Milk.FORMULA, imported = true)
        assertEquals(listOf(at(12), "110 ml", "Expressed milk and formula"), told(last(milk, formula)))
        assertEquals(milk, last(formula, milk)?.first)
    }

    @Test
    fun `a breastfeed tells its minutes and side`() {
        val logged = Entry.Breastfeed(at(15), YOU, Side.LEFT, 25)
        assertEquals(listOf(at(15), "25 min", "Breastfeed, left"), told(last(logged)))
    }

    @Test
    fun `an imported breastfeed without a length tells only its side`() {
        val imported = Entry.Breastfeed(at(15), YOU, Side.RIGHT, 0, imported = true)
        assertEquals(listOf(at(15), null, "Breastfeed, right"), told(last(imported)))
    }

    @Test
    fun `switched sides are one feed, from the first side with all their minutes`() {
        val left = side(at(10), Side.LEFT, at(10, 12))
        val right = side(at(10, 12), Side.RIGHT, at(10, 20))
        val leftAgain = side(at(10, 20), Side.LEFT, at(10, 25))
        val both = "Breastfeed, both sides"
        assertEquals(listOf(at(10), "25 min", both), told(last(left, right, leftAgain)))
        assertEquals(listOf(at(10), "20 min", both), told(last(right, left)))
    }

    @Test
    fun `sides switched within one second are still one feed`() {
        val left = side(at(10), Side.LEFT, at(10))
        val right = side(at(10), Side.RIGHT, at(10))
        assertEquals(listOf(at(10), "2 min", "Breastfeed, both sides"), told(last(left, right)))
    }

    // Review of this change: with three sides from one second, two follow the same one; none may be lost.
    @Test
    fun `a third side begun in the same second still belongs to the feed`() {
        val left = side(at(10), Side.LEFT, at(10)).copy(id = "b")
        val right = side(at(10), Side.RIGHT, at(10)).copy(id = "a")
        val leftAgain = side(at(10), Side.LEFT, at(10, 20)).copy(id = "c")
        assertEquals(listOf(at(10), "22 min", "Breastfeed, both sides"), told(last(left, right, leftAgain)))
        assertNull(last(left, right, leftAgain.copy(minutes = null, ended = null)))
    }

    @Test
    fun `a feed being timed is not the last feed, nor are its sides that already stopped`() {
        val bottle = Entry.Bottle(at(8), YOU, 120, Milk.FORMULA)
        val left = side(at(10), Side.LEFT, at(10, 12))
        assertEquals(at(8), last(bottle, side(at(10), Side.LEFT, null))?.at)
        assertEquals(at(8), last(bottle, left, side(at(10, 12), Side.RIGHT, null))?.at)
        assertNull(last(side(at(10), Side.LEFT, null)))
    }

    @Test
    fun `a meal tells the portion, or its grams, or only the food`() {
        val meal = Entry.Solids(at(11), YOU, "Egg, avocado")
        val food = "Egg, avocado"
        assertEquals(listOf(at(11), "About half", food), told(last(meal.copy(size = Portion.HALF, grams = 40))))
        assertEquals(listOf(at(11), "40 g", food), told(last(meal.copy(grams = 40))))
        assertEquals(listOf(at(11), null, food), told(last(meal)))
        assertEquals("Solids", last(meal.copy(food = " "))?.kind)
    }

    @Test
    fun `nothing logged has no last feed`() {
        assertNull(last())
        assertNull(last(Entry.Nappy(at(14), YOU, NappyKind.WET, rash = false)))
    }

    @Test
    fun `how long ago counts from the feed's start, whichever day it was on`() {
        val now = today.plusDays(1).atTime(0, 30)
        assertEquals("40 min", agoText(at(23, 50), now, Duration.between(at(23, 50), now)))
        assertEquals("24 h 30 min", agoText(at(0), now, Duration.between(at(0), now)))
        val before = today.minusDays(1).atTime(23, 59)
        assertNull(agoText(before, now, Duration.between(before, now)))
    }

    @Test
    fun `a feed logged a little ahead of the clock was just now`() {
        assertEquals("0 min", agoText(at(12, 10), at(12), Duration.ofMinutes(-10)))
    }

    @Test
    fun `the time of a feed names yesterday`() {
        assertEquals("at 13:25", feedTimeText(at(13, 25), at(16)))
        assertEquals("yesterday at 23:50", feedTimeText(at(23, 50), today.plusDays(1).atTime(0, 30)))
        assertEquals("at 23:59", feedTimeText(today.minusDays(2).atTime(23, 59), at(16)))
    }
}
