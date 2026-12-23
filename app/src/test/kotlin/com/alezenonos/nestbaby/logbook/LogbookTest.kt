package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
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
                    Entry.Temperature(at(13, 50), "You", 379),
                ),
            )
        val summary = book.summary(today)
        assertEquals(3, summary.feeds)
        assertEquals(190, summary.bottleMillilitres)
        assertEquals(LocalDateTime.of(2026, 12, 18, 15, 40), book.lastFeed())
        assertEquals(4, summary.nappies)
        assertEquals(2, summary.wet)
        assertEquals(2, summary.dirty)
        assertEquals(1, summary.health)
    }

    // Owner, 2026-12-20: sides switched in one session are one feed, and a feed still running counts from its start.
    private fun side(
        start: LocalDateTime,
        side: Side,
        end: LocalDateTime?,
        by: String = "You",
    ) = Entry.Breastfeed(start, by, side, end?.let { minutesBetween(start, it) }, ended = end)

    @Test
    fun `a feed that switched sides counts once, from its first side`() {
        val book = Logbook(listOf(side(at(10, 12), Side.RIGHT, at(10, 20)), side(at(10), Side.LEFT, at(10, 12))))
        val summary = book.summary(today)
        assertEquals(1, summary.feeds)
        assertEquals(at(10), book.lastFeed())
    }

    @Test
    fun `a feed still running counts once, from its start, after a switch too`() {
        assertEquals(1, Logbook(listOf(side(at(10), Side.LEFT, null))).summary(today).feeds)
        val switched = Logbook(listOf(side(at(10, 12), Side.RIGHT, null), side(at(10), Side.LEFT, at(10, 12))))
        assertEquals(1, switched.summary(today).feeds)
        assertEquals(at(10), switched.lastFeed())
    }

    // Review of PR 55: started, switched and stopped in the same second, each side's start is the other's end,
    // so each looks like the side before the other. The session must still count once, never zero.
    @Test
    fun `sides switched within one second count once`() {
        val left = side(at(10), Side.LEFT, at(10))
        val right = side(at(10), Side.RIGHT, at(10))
        assertEquals(1, Logbook(listOf(right, left)).summary(today).feeds)
        assertEquals(1, Logbook(listOf(left, right)).summary(today).feeds)
        val stillRunning = side(at(10), Side.LEFT, null)
        assertEquals(1, Logbook(listOf(stillRunning, right, left)).summary(today).feeds)
    }

    @Test
    fun `sides that do not join stay separate feeds`() {
        val first = side(at(10), Side.LEFT, at(10, 12))
        val otherParent = listOf(side(at(10, 12), Side.RIGHT, at(10, 20), by = "Sam"), first)
        val sameBreast = listOf(side(at(10, 12), Side.LEFT, at(10, 20)), first)
        val gap = listOf(side(at(10, 13), Side.RIGHT, at(10, 20)), first)
        val byHand =
            listOf(Entry.Breastfeed(at(10, 12), "You", Side.RIGHT, 8), Entry.Breastfeed(at(10), "You", Side.LEFT, 12))
        for (entries in listOf(otherParent, sameBreast, gap, byHand)) {
            assertEquals(2, Logbook(entries).summary(today).feeds)
        }
    }

    @Test
    fun `an empty log has no last feed`() {
        assertNull(Logbook(emptyList()).lastFeed())
    }

    @Test
    fun `the sample day is anchored to now`() {
        val now = LocalDateTime.of(2026, 12, 18, 16, 5)
        val book = sampleLogbook(now)
        assertEquals(true, book.entries.all { !it.at.isAfter(now) })
        assertEquals(true, book.summary(today).feeds > 0)
    }

    @Test
    fun `replace keeps the id, the author and one entry`() {
        val nappy = Entry.Nappy(at(9), "Sam", NappyKind.WET, rash = false)
        val book = Logbook(listOf(nappy)).replace(nappy.copy(kind = NappyKind.DRY))
        assertEquals(1, book.entries.size)
        val only = book.entries.single() as Entry.Nappy
        assertEquals(NappyKind.DRY, only.kind)
        assertEquals("Sam", only.by)
        assertEquals(nappy.id, only.id)
    }

    @Test
    fun `remove takes out only the entry with that id`() {
        val first = Entry.Nappy(at(9), "You", NappyKind.WET, rash = false)
        val twin = first.copy(id = newId())
        val book = Logbook(listOf(first, twin)).remove(first.id)
        assertEquals(listOf(twin.id), book.entries.map { it.id })
    }

    @Test
    fun `replace with an unknown id changes nothing`() {
        val nappy = Entry.Nappy(at(9), "You", NappyKind.WET, rash = false)
        val book = Logbook(listOf(nappy))
        assertEquals(book.entries, book.replace(nappy.copy(id = newId(), kind = NappyKind.DRY)).entries)
    }

    @Test
    fun `find returns the entry with that id or nothing`() {
        val nappy = Entry.Nappy(at(9), "You", NappyKind.WET, rash = false)
        val book = Logbook(listOf(nappy))
        assertEquals(nappy, book.find(nappy.id))
        assertNull(book.find(newId()))
    }

    @Test
    fun `every new entry gets its own id`() {
        val a = Entry.Nappy(at(9), "You", NappyKind.WET, rash = false)
        val b = Entry.Nappy(at(9), "You", NappyKind.WET, rash = false)
        assertNotEquals(a.id, b.id)
    }

    // Issue 101: Today said "None yet" after midnight, minutes after the last feed.
    @Test
    fun `the last feed counts across midnight, while the day's count starts again`() {
        val feed = Entry.Bottle(at(23, 50, day = today.minusDays(1)), "You", 70, Milk.FORMULA)
        val book = Logbook(listOf(Entry.Nappy(at(0, 10), "You", NappyKind.WET, rash = false), feed))
        assertEquals(feed.at, book.lastFeed())
        assertEquals(0, book.summary(today).feeds)
    }
}
