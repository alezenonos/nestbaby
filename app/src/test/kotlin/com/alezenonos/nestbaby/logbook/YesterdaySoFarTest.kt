package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * The approved plan of 2026-12-25: counted up to the same time yesterday, and nothing for what was not logged at
 * all that day.
 */
class YesterdaySoFarTest {
    private val today = LocalDate.of(2026, 12, 18)
    private val yesterday = today.minusDays(1)

    private fun at(
        hour: Int,
        minute: Int = 0,
        day: LocalDate = yesterday,
    ): LocalDateTime = day.atTime(hour, minute)

    private fun now(
        hour: Int,
        minute: Int = 0,
    ) = at(hour, minute, today)

    private fun nappy(at: LocalDateTime) = Entry.Nappy(at, "You", NappyKind.WET, rash = false)

    private fun bottle(
        at: LocalDateTime,
        millilitres: Int,
    ) = Entry.Bottle(at, "You", millilitres, Milk.FORMULA)

    @Test
    fun `yesterday is counted up to the same time of day`() {
        val book =
            Logbook(
                listOf(
                    bottle(at(9, day = today), 200),
                    bottle(at(15, 40), 70),
                    bottle(at(15, 41), 90),
                    Entry.Solids(at(12), "You", "Egg", 20),
                    nappy(at(0)),
                    nappy(at(23)),
                    nappy(at(23, 59, yesterday.minusDays(1))),
                ),
            )
        assertEquals(YesterdaySoFar(feeds = 2, bottleMillilitres = 70, nappies = 1), book.yesterdaySoFar(now(15, 40)))
    }

    @Test
    fun `what was not logged at all yesterday has no count`() {
        val none = YesterdaySoFar(null, null, null)
        assertEquals(none, Logbook(emptyList()).yesterdaySoFar(now(12)))
        val daysAround = Logbook(listOf(nappy(at(9, day = today)), nappy(at(9, day = yesterday.minusDays(1)))))
        assertEquals(none, daysAround.yesterdaySoFar(now(12)))
        val breastOnly = Logbook(listOf(Entry.Breastfeed(at(9), "You", Side.LEFT, 14)))
        assertEquals(YesterdaySoFar(1, null, null), breastOnly.yesterdaySoFar(now(12)))
    }

    @Test
    fun `what was only logged later yesterday counts as none so far`() {
        val book = Logbook(listOf(bottle(at(20), 70), nappy(at(21))))
        assertEquals(YesterdaySoFar(0, 0, 0), book.yesterdaySoFar(now(8)))
    }

    @Test
    fun `a bottle of both milks brought in from another app is one feed of all its millilitres`() {
        val milks =
            listOf(Milk.EXPRESSED, Milk.FORMULA).map { bottle(at(9), 60).copy(milk = it, imported = true) }
        assertEquals(YesterdaySoFar(1, 120, null), Logbook(milks).yesterdaySoFar(now(12)))
    }

    @Test
    fun `sides switched yesterday are one feed`() {
        val first = Entry.Breastfeed(at(10), "You", Side.LEFT, 12, ended = at(10, 12))
        val second = Entry.Breastfeed(at(10, 12), "You", Side.RIGHT, 8, ended = at(10, 20))
        assertEquals(1, Logbook(listOf(second, first)).yesterdaySoFar(now(12)).feeds)
    }

    @Test
    fun `the line gives the count with its unit`() {
        assertEquals("4 by this time yesterday", byThisTimeText(4))
        assertEquals("530 ml by this time yesterday", byThisTimeText(530, "ml"))
        assertEquals("0 by this time yesterday", byThisTimeText(0))
    }
}
