package com.alezenonos.nestbaby.quicklog

import com.alezenonos.nestbaby.logbook.DoseUnit
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Milk
import com.alezenonos.nestbaby.logbook.NappyKind
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.logbook.YOU
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

// Expected values follow docs/superpowers/specs/2026-12-25-quick-buttons-design.md: the 14 days before the
// week that today is in, Monday to Sunday.
class QuickButtonsTest {
    private val friday = LocalDate.of(2026, 12, 25)
    private val now = friday.atTime(16, 5)

    /** The last day counted for [friday]: the Sunday before its week. */
    private val sunday = LocalDateTime.of(2026, 12, 20, 23, 59)

    /** The first moment counted for [friday]: 14 days before its week's Monday. */
    private val firstMonday = LocalDateTime.of(2026, 12, 7, 0, 0)

    private fun bottle(
        at: LocalDateTime,
        millilitres: Int = 200,
        milk: Milk = Milk.FORMULA,
        brand: String = "",
        variation: String = "",
    ) = Entry.Bottle(at, "Sam", millilitres, milk, brand = brand, variation = variation)

    private fun nappy(at: LocalDateTime) = Entry.Nappy(at, "Sam", NappyKind.WET, rash = false)

    private fun solids(at: LocalDateTime) = Entry.Solids(at, "Sam", "Banana")

    private fun left(
        at: LocalDateTime,
        minutes: Int? = 10,
    ) = Entry.Breastfeed(at, "Sam", Side.LEFT, minutes)

    private fun book(vararg entries: Entry) = Logbook(entries.toList())

    @Test
    fun `every entry has its kind`() {
        val kinds =
            listOf(
                left(now),
                bottle(now),
                solids(now),
                nappy(now),
                Entry.Medicine(now, YOU, "Vitamin D", "1", DoseUnit.DROPS),
                Entry.Temperature(now, YOU, 372),
                Entry.Vaccine(now, YOU, "MMR"),
                Entry.Growth(now, YOU, grams = 9000),
            ).map { it.kind }
        assertEquals(LogKind.entries - LogKind.MEMORY, kinds)
    }

    @Test
    fun `a cream has no button, however often it is logged`() {
        val cream = Entry.Cream(sunday, "Sam", "Barrier cream")
        assertNull(cream.kind)
        val book = book(cream, cream.copy(id = "2"), cream.copy(id = "3"), cream.copy(id = "4"), solids(sunday))
        val top = book.mostLogged(friday, LogKind.entries)
        assertEquals(listOf(LogKind.SOLIDS, LogKind.BREASTFEED, LogKind.BOTTLE), top)
    }

    @Test
    fun `the three kinds logged most come first, most logged first`() {
        val book =
            book(
                solids(sunday),
                solids(sunday.minusDays(1)),
                nappy(sunday),
                bottle(sunday),
                bottle(sunday.minusDays(1)),
                bottle(sunday.minusDays(2)),
                nappy(sunday.minusDays(3)),
                nappy(sunday.minusDays(4)),
                nappy(sunday.minusDays(5)),
                left(sunday),
            )
        assertEquals(listOf(LogKind.NAPPY, LogKind.BOTTLE, LogKind.SOLIDS), book.mostLogged(friday, LogKind.entries))
    }

    @Test
    fun `with nothing logged the three are breastfeed, bottle and nappy`() {
        val usual = listOf(LogKind.BREASTFEED, LogKind.BOTTLE, LogKind.NAPPY)
        assertEquals(usual, book().mostLogged(friday, LogKind.entries))
    }

    @Test
    fun `kinds logged this week or before the 14 days do not count`() {
        val outside =
            book(solids(friday.atTime(8, 0)), solids(sunday.plusMinutes(1)), solids(firstMonday.minusSeconds(1)))
        assertEquals(book().mostLogged(friday, LogKind.entries), outside.mostLogged(friday, LogKind.entries))
        assertEquals(LogKind.SOLIDS, book(solids(sunday)).mostLogged(friday, LogKind.entries).first())
        assertEquals(LogKind.SOLIDS, book(solids(firstMonday)).mostLogged(friday, LogKind.entries).first())
    }

    @Test
    fun `the week starts on Monday, so the three can change that day and not before`() {
        val book = book(solids(LocalDateTime.of(2026, 12, 23, 12, 0)))
        val nextSunday = LocalDate.of(2026, 12, 27)
        assertEquals(LogKind.BREASTFEED, book.mostLogged(nextSunday, LogKind.entries).first())
        assertEquals(LogKind.SOLIDS, book.mostLogged(nextSunday.plusDays(1), LogKind.entries).first())
    }

    @Test
    fun `the three come from the kinds that are on`() {
        val on = listOf(LogKind.SOLIDS, LogKind.MEDICINE, LogKind.GROWTH, LogKind.MEMORY)
        val book = book(nappy(sunday), left(sunday))
        assertEquals(listOf(LogKind.SOLIDS, LogKind.MEDICINE, LogKind.GROWTH), book.mostLogged(friday, on))
        assertEquals(listOf(LogKind.MEMORY), book.mostLogged(friday, listOf(LogKind.MEMORY)))
    }

    @Test
    fun `a feed on both sides counts once`() {
        val switched = sunday.minusHours(2)
        val first = left(switched.minusMinutes(10)).copy(ended = switched)
        val second = Entry.Breastfeed(switched, "Sam", Side.RIGHT, 5)
        val book = book(first, second, nappy(sunday), nappy(sunday.minusDays(1)))
        assertEquals(LogKind.NAPPY, book.mostLogged(friday, LogKind.entries).first())
    }

    @Test
    fun `the amounts are the three most logged, smallest first`() {
        val amounts = listOf(200, 200, 200, 280, 280, 120, 120, 150)
        val bottles = amounts.mapIndexed { i, ml -> bottle(sunday.minusHours(i.toLong()), ml) }
        assertEquals(listOf(120, 200, 280), Logbook(bottles).usualAmounts(friday, Milk.FORMULA))
    }

    @Test
    fun `fewer than three amounts are filled up from 60, 90 and 120`() {
        assertEquals(listOf(60, 90, 120), book().usualAmounts(friday, Milk.FORMULA))
        assertEquals(listOf(60, 90, 200), book(bottle(sunday, 200)).usualAmounts(friday, Milk.FORMULA))
        val withNinety = book(bottle(sunday, 200), bottle(sunday, 90))
        assertEquals(listOf(60, 90, 200), withNinety.usualAmounts(friday, Milk.FORMULA))
    }

    @Test
    fun `amounts of the other milk, of other weeks or not recorded do not count`() {
        val book =
            book(
                bottle(sunday, 200, Milk.EXPRESSED),
                bottle(sunday, 0),
                bottle(friday.atTime(9, 0), 210),
                bottle(firstMonday.minusDays(1), 220),
            )
        assertEquals(listOf(60, 90, 120), book.usualAmounts(friday, Milk.FORMULA))
        assertEquals(listOf(60, 90, 200), book.usualAmounts(friday, Milk.EXPRESSED))
    }

    @Test
    fun `a quick bottle has the last milk, brand and variation, and is logged by this parent now`() {
        val last = bottle(sunday, 200, brand = "Kendamil", variation = "Goat")
        val quick = book(last).nextBottle(280, now)
        assertEquals(Entry.Bottle(now, YOU, 280, Milk.FORMULA, "", quick.id, null, "Kendamil", "Goat"), quick)
    }

    @Test
    fun `a quick bottle after expressed milk names no brand`() {
        val book = book(bottle(now, milk = Milk.EXPRESSED), bottle(sunday, brand = "Kendamil", variation = "Goat"))
        val quick = book.nextBottle(90, now)
        assertEquals(listOf(Milk.EXPRESSED, "", ""), listOf(quick.milk, quick.brand, quick.variation))
        assertEquals(Milk.FORMULA, book().nextBottle(90, now).milk)
    }

    @Test
    fun `a quick bottle does not reach back to a brand the last formula bottle did not name`() {
        val book = book(bottle(now), bottle(sunday, brand = "Kendamil", variation = "Goat"))
        assertEquals("Bottle, formula", bottleTitle(book.nextBottle(90, now)))
    }

    @Test
    fun `a bottle card says which milk its buttons save`() {
        assertEquals("Bottle, Kendamil Goat", bottleTitle(bottle(now, brand = "Kendamil", variation = "Goat")))
        assertEquals("Bottle, Kendamil", bottleTitle(bottle(now, brand = "Kendamil")))
        assertEquals("Bottle, formula", bottleTitle(bottle(now)))
        assertEquals("Bottle, expressed milk", bottleTitle(bottle(now, milk = Milk.EXPRESSED)))
    }

    @Test
    fun `the next side is the one not used last`() {
        assertEquals(Side.RIGHT, book(left(now), nappy(now)).nextSide())
        assertEquals(Side.LEFT, book(Entry.Breastfeed(now, YOU, Side.RIGHT, 5), left(sunday)).nextSide())
        assertNull(book(nappy(now)).nextSide())
    }

    @Test
    fun `a card says what was last logged and when`() {
        val book =
            book(
                bottle(friday.atTime(8, 17)),
                nappy(friday.minusDays(1).atTime(9, 10)),
                solids(friday.minusDays(1).atTime(15, 10)),
                left(friday.minusDays(2).atTime(7, 0)),
                Entry.Temperature(friday.atTime(9, 5), YOU, 372),
                Entry.Vaccine(sunday, YOU, "MMR"),
            )
        assertEquals("Last 200 ml at 08:17", book.lastLogged(LogKind.BOTTLE, now))
        assertEquals("Last wet, yesterday at 09:10", book.lastLogged(LogKind.NAPPY, now))
        assertEquals("Last yesterday at 15:10", book.lastLogged(LogKind.SOLIDS, now))
        assertEquals("Last left on 23-12-2026", book.lastLogged(LogKind.BREASTFEED, now))
        assertEquals("Last today at 09:05", book.lastLogged(LogKind.TEMPERATURE, now))
        assertEquals("Last on 20-12-2026", book.lastLogged(LogKind.VACCINE, now))
        assertEquals("Nothing logged yet", book.lastLogged(LogKind.MEDICINE, now))
    }

    @Test
    fun `a bottle without an amount says only when, and a running feed says so`() {
        assertEquals("Last today at 08:17", book(bottle(friday.atTime(8, 17), 0)).lastLogged(LogKind.BOTTLE, now))
        val running = book(left(friday.atTime(16, 0), minutes = null))
        assertEquals("Feeding on the left since 16:00", running.lastLogged(LogKind.BREASTFEED, now))
    }

    @Test
    fun `the bar says what was saved`() {
        assertEquals("Bottle, 200 ml saved", savedText(bottle(now)))
        assertEquals("Wet nappy saved", savedText(nappy(now)))
        assertEquals("Wet and dirty nappy saved", savedText(nappy(now).copy(kind = NappyKind.BOTH)))
    }
}
