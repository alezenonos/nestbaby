package com.alezenonos.nestbaby.printing

import com.alezenonos.nestbaby.logbook.ANOTHER_APP
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.GrowthMeasure
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.Milk
import com.alezenonos.nestbaby.logbook.NappyKind
import com.alezenonos.nestbaby.logbook.SOMEONE
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.logbook.YOU
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** Design (2026-12-25-first-year-page-design.md): the numbers on the page. */
class FirstYearTest {
    private val born = LocalDate.of(2025, 3, 10)
    private val noon = born.atTime(12, 0)

    private fun year(vararg entries: Entry) = Logbook(entries.toList()).firstYear(born, "Alex")

    private fun totals(vararg entries: Entry) = year(*entries)?.totals.orEmpty().map { "${it.number} ${it.label}" }

    private fun bottle(
        at: LocalDateTime,
        millilitres: Int = 0,
        by: String = YOU,
    ) = Entry.Bottle(at, by, millilitres, Milk.FORMULA)

    private fun meal(
        food: String,
        at: LocalDateTime = noon,
    ) = Entry.Solids(at, YOU, food)

    private fun breast(
        at: LocalDateTime,
        minutes: Int?,
        side: Side = Side.LEFT,
        ended: LocalDateTime? = null,
    ) = Entry.Breastfeed(at, YOU, side, minutes, ended = ended)

    @Test
    fun `the year is offered from the first birthday on`() {
        assertFalse(hadFirstYear(born, LocalDate.of(2026, 3, 9)))
        assertTrue(hadFirstYear(born, LocalDate.of(2026, 3, 10)))
    }

    @Test
    fun `the page is called after the baby`() = assertEquals("Mia's first year", firstYearTitle("Mia"))

    @Test
    fun `the year ends the day before the first birthday`() {
        val year = year(bottle(noon))!!

        assertEquals(LocalDate.of(2026, 3, 9), year.lastDay)
        assertEquals("10 March 2025 to 9 March 2026", year.dates)
    }

    @Test
    fun `only the year itself is counted`() {
        val entries =
            arrayOf(
                bottle(born.minusDays(1).atTime(23, 59)),
                bottle(born.atStartOfDay().plusHours(9)),
                bottle(LocalDateTime.of(2026, 3, 9, 23, 59)),
                bottle(LocalDateTime.of(2026, 3, 10, 0, 0)),
            )

        assertEquals(listOf("2 feeds"), totals(*entries))
    }

    @Test
    fun `there is no page when nothing it shows was logged in the year`() {
        assertNull(year())
        assertNull(year(bottle(born.plusYears(2).atTime(9, 0))))
        assertNull(year(Entry.Temperature(noon, YOU, 378)))
    }

    @Test
    fun `the numbers come in one order and large ones are easy to read`() {
        val feeds = List(1_200) { bottle(noon.plusHours(1), 150) }
        val nappies = List(2) { Entry.Nappy(noon, YOU, NappyKind.WET, rash = false) }
        val rest = listOf(breast(noon, 125), bottle(born.plusDays(3).atTime(5, 59)), meal("Egg, Avocado"))

        val expected =
            listOf(
                "1,203 feeds",
                "2 nappies",
                "180 litres of milk from bottles",
                "2 hours of breastfeeding",
                "1 feed between midnight and 6",
                "2 foods tasted",
            )
        assertEquals(expected, totals(*(feeds + nappies + rest).toTypedArray()))
    }

    @Test
    fun `one of something is not many`() {
        val entries =
            arrayOf(
                bottle(noon, 1_000),
                breast(noon, 60),
                Entry.Nappy(noon, YOU, NappyKind.DRY, rash = false),
                meal("Egg"),
            )

        val expected =
            listOf("3 feeds", "1 nappy", "1 litre of milk from bottles", "1 hour of breastfeeding", "1 food tasted")
        assertEquals(expected, totals(*entries))
    }

    // Issue 192: 1,998 ml read as "1 litre", and 999 ml and 59 minutes were not on the page at all.
    @Test
    fun `litres are given to the nearest whole one`() {
        fun litres(vararg millilitres: Int) = totals(*millilitres.map { bottle(noon, it) }.toTypedArray()).last()

        assertEquals("1 litre of milk from bottles", litres(500))
        assertEquals("1 litre of milk from bottles", litres(999))
        assertEquals("1 litre of milk from bottles", litres(1_000))
        assertEquals("1 litre of milk from bottles", litres(1_001))
        assertEquals("1 litre of milk from bottles", litres(1_000, 499))
        assertEquals("2 litres of milk from bottles", litres(1_000, 500))
        assertEquals("2 litres of milk from bottles", litres(999, 999))
    }

    @Test
    fun `hours are given to the nearest whole one`() {
        fun hours(vararg minutes: Int) = totals(*minutes.map { breast(noon, it) }.toTypedArray()).last()

        assertEquals("1 hour of breastfeeding", hours(30))
        assertEquals("1 hour of breastfeeding", hours(59))
        assertEquals("1 hour of breastfeeding", hours(60))
        assertEquals("1 hour of breastfeeding", hours(61))
        assertEquals("1 hour of breastfeeding", hours(60, 29))
        assertEquals("2 hours of breastfeeding", hours(60, 30))
    }

    @Test
    fun `less than half a litre or half an hour is said to be under one, and nothing at all is left out`() {
        assertEquals(listOf("1 feed", "Under 1 litre of milk from bottles"), totals(bottle(noon, 1)))
        assertEquals(listOf("1 feed", "Under 1 litre of milk from bottles"), totals(bottle(noon, 499)))
        assertEquals(listOf("1 feed", "Under 1 hour of breastfeeding"), totals(breast(noon, 1)))
        assertEquals(listOf("1 feed", "Under 1 hour of breastfeeding"), totals(breast(noon, 29)))
        assertEquals(listOf("1 feed"), totals(bottle(noon, 0)))
    }

    @Test
    fun `night feeds begin from midnight and before six`() {
        val nights = listOf(0 to 0, 5 to 59, 6 to 0, 23 to 59).map { (h, m) -> bottle(born.plusDays(1).atTime(h, m)) }

        assertEquals(listOf("4 feeds", "2 feeds between midnight and 6"), totals(*nights.toTypedArray()))
    }

    @Test
    fun `a feed that switched sides counts once, and the minutes of both`() {
        val switched = noon.plusMinutes(40)
        val left = breast(noon, 40, ended = switched)
        val right = breast(switched, 20, Side.RIGHT, ended = switched.plusMinutes(20))

        val year = year(left, right)!!
        assertEquals(listOf("1 feed", "1 hour of breastfeeding"), year.totals.map { "${it.number} ${it.label}" })
        assertEquals(1, year.months.first().getValue(FeedKind.BREASTFEEDS))
    }

    @Test
    fun `an imported bottle of both milks counts once, with all its millilitres`() {
        val night = born.plusDays(1).atTime(3, 0)
        val milk = Entry.Bottle(night, ANOTHER_APP, 700, Milk.EXPRESSED, imported = true)
        val formula = Entry.Bottle(night, ANOTHER_APP, 400, Milk.FORMULA, imported = true)

        val year = year(milk, formula)!!
        assertEquals(
            listOf("1 feed", "1 litre of milk from bottles", "1 feed between midnight and 6"),
            year.totals.map { "${it.number} ${it.label}" },
        )
        assertEquals(1, year.months.first().getValue(FeedKind.BOTTLES))
    }

    @Test
    fun `foods are counted once each, and rounded down once there are many`() {
        fun foods(count: Int) = totals(meal(List(count) { "Food $it" }.joinToString(", "))).last()

        assertEquals(listOf("2 feeds", "2 foods tasted"), totals(meal("Egg, avocado"), meal("AVOCADO, egg")))
        assertEquals("10 foods tasted", foods(10))
        assertEquals("Over 10 foods tasted", foods(11))
        assertEquals("Over 10 foods tasted", foods(20))
        assertEquals("Over 40 foods tasted", foods(47))
    }

    @Test
    fun `a meal whose food nobody noted is a feed but no food`() {
        assertEquals(listOf("1 feed"), totals(meal("")))
    }

    @Test
    fun `feeds are in the month of life they began in`() {
        val entries =
            arrayOf(
                breast(LocalDateTime.of(2025, 4, 9, 23, 0), 10),
                bottle(LocalDateTime.of(2025, 4, 10, 1, 0)),
                bottle(LocalDateTime.of(2025, 4, 11, 1, 0)),
                meal("Egg", LocalDateTime.of(2026, 3, 9, 12, 0)),
            )

        val months = year(*entries)!!.months
        assertEquals(12, months.size)
        assertEquals(mapOf(FeedKind.BREASTFEEDS to 1), months[0])
        assertEquals(mapOf(FeedKind.BOTTLES to 2), months[1])
        assertEquals(mapOf(FeedKind.MEALS to 1), months[11])
        assertTrue(months.subList(2, 11).all { it.isEmpty() })
    }

    @Test
    fun `a baby born on the 31st has twelve months, and none is missed`() {
        val late = LocalDate.of(2025, 1, 31)
        val february = listOf(LocalDate.of(2025, 2, 27), LocalDate.of(2025, 2, 28))
        val days = february + listOf(LocalDate.of(2025, 3, 30), LocalDate.of(2025, 3, 31))
        val months = Logbook(days.map { bottle(it.atTime(9, 0)) }).firstYear(late, null)!!.months

        assertEquals(listOf(1, 2, 1), months.take(3).map { it.getValue(FeedKind.BOTTLES) })
    }

    @Test
    fun `growth goes from the first to the last measurement of the year`() {
        val entries =
            arrayOf(
                Entry.Growth(noon, YOU, grams = 3_200, lengthMm = 495),
                Entry.Growth(noon.plusMonths(3), YOU, grams = 6_000),
                Entry.Growth(noon.plusMonths(8), YOU, grams = 8_640, headMm = 440),
                Entry.Growth(noon.plusYears(1), YOU, grams = 10_000),
            )

        val expected =
            listOf(
                Grown(GrowthMeasure.WEIGHT, "3.2 kg", "8.64 kg", "At birth to 10 November 2025"),
                Grown(GrowthMeasure.LENGTH, null, "49.5 cm", "At birth"),
                Grown(GrowthMeasure.HEAD, null, "44.0 cm", "10 November 2025"),
            )
        assertEquals(expected, year(*entries)!!.growth)
    }

    @Test
    fun `growth first measured after birth says when`() {
        val entries =
            arrayOf(
                Entry.Growth(noon.plusDays(5), YOU, grams = 3_100),
                Entry.Growth(noon.plusDays(5).plusHours(1), YOU, grams = 3_150),
                Entry.Growth(noon.plusMonths(1), YOU, grams = 4_000),
            )

        val weight = year(*entries)!!.growth.single()
        assertEquals("15 March 2025 to 10 April 2025", weight.dates)
        assertEquals("3.1 kg", weight.first)
    }

    @Test
    fun `two measurements on one day give that day once`() {
        val first = Entry.Growth(noon, YOU, grams = 3_100)
        val entries = arrayOf(first, Entry.Growth(noon.plusHours(1), YOU, grams = 3_150))

        assertEquals(Grown(GrowthMeasure.WEIGHT, null, "3.15 kg", "At birth"), year(*entries)!!.growth.single())
    }

    @Test
    fun `the page says who logged, by name, and on how many days there were feeds`() {
        val entries =
            arrayOf(
                bottle(noon, by = "Sam"),
                bottle(noon.plusHours(3)),
                bottle(noon.plusDays(1)),
                Entry.Nappy(noon, "Popi", NappyKind.WET, rash = false),
                Entry.Temperature(noon, "Jo", 378),
            )

        val expected = "Counted from what Alex, Popi and Sam logged. Feeds were logged on 2 of the 365 days."
        assertEquals(expected, year(*entries)!!.counted)
    }

    @Test
    fun `whoever has left the family is counted without a name`() {
        val days = "Feeds were logged on 1 of the 365 days."
        val gone = bottle(noon, by = SOMEONE)

        assertEquals("Counted from what others logged. $days", year(gone)!!.counted)
        val all = year(gone, bottle(noon, by = "Sam"), bottle(noon))!!.counted
        assertEquals("Counted from what Alex, Sam and others logged. $days", all)
    }

    @Test
    fun `what an import brought in is said`() {
        val imported = bottle(noon, by = ANOTHER_APP)
        val days = "Feeds were logged on 1 of the 365 days."

        assertEquals("Counted from what was brought in from another app. $days", year(imported)!!.counted)
        val both = year(imported, bottle(noon))!!.counted
        assertEquals("Counted from what Alex logged and what was brought in from another app. $days", both)
    }

    @Test
    fun `a year with a leap day has 366 days, and without feeds no days are given`() {
        val leap = LocalDate.of(2023, 6, 1)
        val fed = Logbook(listOf(bottle(leap.atTime(9, 0), by = "Sam"))).firstYear(leap, "Alex")!!
        assertEquals("Counted from what Sam logged. Feeds were logged on 1 of the 366 days.", fed.counted)

        assertEquals("Counted from what Alex logged.", year(Entry.Growth(noon, YOU, grams = 3_000))!!.counted)
    }

    @Test
    fun `a parent whose name the phone does not know is not named`() {
        val counted = Logbook(listOf(bottle(noon))).firstYear(born, null)!!.counted

        assertEquals("Feeds were logged on 1 of the 365 days.", counted)
    }

    @Test
    fun `the page starts with the newest photo up to the first birthday`() {
        fun memory(date: LocalDate) = Memory("$date", date, YOU, id = "$date")
        val birthday = memory(born.plusYears(1))
        val after = memory(born.plusYears(1).plusDays(1))
        val muchLater = memory(born.plusYears(2))
        val before = memory(born.plusMonths(2))

        assertEquals(birthday, listOf(after, birthday, before).startWith(born))
        assertEquals(after, listOf(muchLater, after).startWith(born))
        assertNull(emptyList<Memory>().startWith(born))
    }
}
