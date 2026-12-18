package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class LogbookTest {
    private val today = LocalDate.of(2026, 12, 18)

    private fun at(
        hour: Int,
        minute: Int = 0,
        day: LocalDate = today,
    ) = day.atTime(hour, minute)

    @Test
    fun `adding keeps the newest entry first`() {
        val book =
            Logbook(emptyList())
                .add(Entry.Nappy(at(9), "You", NappyKind.WET, rash = false))
                .add(Entry.Nappy(at(11), "You", NappyKind.DRY, rash = false))
                .add(Entry.Nappy(at(10), "You", NappyKind.DIRTY, rash = false))
        assertEquals(listOf(11, 10, 9), book.entries.map { it.at.hour })
    }

    @Test
    fun `days group entries newest day first`() {
        val yesterday = today.minusDays(1)
        val book =
            Logbook(
                listOf(
                    Entry.Nappy(at(9, day = yesterday), "You", NappyKind.WET, rash = false),
                    Entry.Nappy(at(8), "You", NappyKind.WET, rash = false),
                    Entry.Nappy(at(12), "You", NappyKind.WET, rash = false),
                ),
            )
        val days = book.byDay()
        assertEquals(listOf(today, yesterday), days.map { it.date })
        assertEquals(listOf(12, 8), days.first().entries.map { it.at.hour })
    }

    @Test
    fun `a filter keeps one category`() {
        val book =
            Logbook(
                listOf(
                    Entry.Nappy(at(9), "You", NappyKind.WET, rash = false),
                    Entry.Bottle(at(10), "You", 70, Milk.FORMULA),
                ),
            )
        assertEquals(listOf(Category.FEED), book.only(Category.FEED).entries.map { it.category })
        assertEquals(2, book.only(null).entries.size)
    }

    @Test
    fun `the day's summary counts feeds, bottles and nappies`() {
        val book =
            Logbook(
                listOf(
                    Entry.Bottle(at(15, 40), "You", 70, Milk.FORMULA),
                    Entry.Bottle(at(12), "You", 120, Milk.EXPRESSED),
                    Entry.Breastfeed(at(9), "You", Side.LEFT, 14),
                    Entry.Bottle(at(23, day = today.minusDays(1)), "You", 500, Milk.FORMULA),
                    Entry.Nappy(at(8), "Sam", NappyKind.WET, rash = false),
                    Entry.Nappy(at(10), "Sam", NappyKind.DIRTY, rash = false),
                    Entry.Nappy(at(11), "Sam", NappyKind.BOTH, rash = false),
                    Entry.Nappy(at(13), "Sam", NappyKind.DRY, rash = false),
                    Entry.Temperature(at(13, 50), "You", 37.9),
                ),
            )
        val summary = book.summary(today)
        assertEquals(3, summary.feeds)
        assertEquals(190, summary.bottleMillilitres)
        assertEquals(LocalDateTime.of(2026, 12, 18, 15, 40), summary.lastFeed)
        assertEquals(4, summary.nappies)
        assertEquals(2, summary.wet)
        assertEquals(2, summary.dirty)
        assertEquals(1, summary.health)
    }

    @Test
    fun `an empty day has no last feed`() {
        assertNull(Logbook(emptyList()).summary(today).lastFeed)
    }

    @Test
    fun `the sample day is anchored to now`() {
        val now = LocalDateTime.of(2026, 12, 18, 16, 5)
        val book = sampleLogbook(now)
        assertEquals(true, book.entries.all { !it.at.isAfter(now) })
        assertEquals(true, book.summary(today).feeds > 0)
    }
}
