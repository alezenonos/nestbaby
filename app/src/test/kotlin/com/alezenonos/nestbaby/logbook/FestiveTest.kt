package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import java.time.LocalDate

/** Design, Festive touches: which touch a date suggests. Easter dates are from published church calendars. */
class FestiveTest {
    private val born = LocalDate.of(2025, 9, 19)

    private fun suggested(
        date: String,
        choice: FestiveChoice = FestiveChoice(),
        country: String = "CY",
        born: LocalDate = this.born,
    ) = FestiveTips(born, country, choice).on(LocalDate.parse(date))

    @ParameterizedTest
    @CsvSource(
        "2026-11-30,",
        "2026-12-01,CHRISTMAS",
        "2026-12-31,CHRISTMAS",
        "2027-01-01,CHRISTMAS",
        "2027-01-06,CHRISTMAS",
        "2027-01-07,",
    )
    fun `Christmas is from 1 December to 6 January`(
        date: String,
        touch: Festive?,
    ) = assertEquals(touch, suggested(date))

    @ParameterizedTest
    @CsvSource(
        "2026-09-15,",
        "2026-09-16,BIRTHDAY",
        "2026-09-19,BIRTHDAY",
        "2026-09-22,BIRTHDAY",
        "2026-09-23,",
        "2027-09-19,BIRTHDAY",
    )
    fun `a birthday is the week around it`(
        date: String,
        touch: Festive?,
    ) = assertEquals(touch, suggested(date))

    @ParameterizedTest
    @ValueSource(strings = ["2025-09-16", "2025-09-19", "2025-09-22"])
    fun `being born is not a birthday`(date: String) = assertNull(suggested(date))

    @Test
    fun `a birthday at the turn of the year reaches both years`() {
        val newYear = LocalDate.of(2025, 1, 1)
        val none = FestiveChoice(off = setOf(Festive.CHRISTMAS))
        assertEquals(Festive.BIRTHDAY, suggested("2025-12-30", none, born = newYear))
        val newYearsEve = LocalDate.of(2024, 12, 31)
        assertEquals(Festive.BIRTHDAY, suggested("2026-01-02", none, born = newYearsEve))
    }

    @Test
    fun `a baby born on 29 February has a birthday every year`() {
        val leap = LocalDate.of(2024, 2, 29)
        assertEquals(Festive.BIRTHDAY, suggested("2025-02-28", born = leap))
        assertEquals(Festive.BIRTHDAY, suggested("2028-02-29", born = leap))
    }

    @Test
    fun `a birthday comes before the season it falls in`() {
        assertEquals(Festive.BIRTHDAY, suggested("2026-12-19", born = LocalDate.of(2025, 12, 19)))
        assertEquals(Festive.BIRTHDAY, suggested("2026-07-01", born = LocalDate.of(2025, 7, 1)))
    }

    @ParameterizedTest
    @CsvSource(
        "2024,2024-03-31,2024-05-05",
        "2025,2025-04-20,2025-04-20",
        "2026,2026-04-05,2026-04-12",
        "2027,2027-03-28,2027-05-02",
        "2028,2028-04-16,2028-04-16",
        "2030,2030-04-21,2030-04-28",
        "2038,2038-04-25,2038-04-25",
        "2049,2049-04-18,2049-04-25",
        "2076,2076-04-19,2076-04-26",
    )
    fun `Easter Sunday`(
        year: Int,
        western: LocalDate,
        orthodox: LocalDate,
    ) {
        assertEquals(western, Easter.WESTERN.sunday(year))
        assertEquals(orthodox, Easter.ORTHODOX.sunday(year))
    }

    @ParameterizedTest
    @CsvSource(
        "2027-03-20,",
        "2027-03-21,EASTER",
        "2027-04-04,EASTER",
        "2027-04-05,",
        "2027-04-24,",
        "2027-04-25,EASTER",
        "2027-05-09,EASTER",
        "2027-05-10,",
    )
    fun `Easter is the week before to the week after, around both until the family picks`(
        date: String,
        touch: Festive?,
    ) = assertEquals(touch, suggested(date))

    @Test
    fun `a family that picked its Easter is offered only that one`() {
        val orthodox = FestiveChoice(easter = Easter.ORTHODOX)
        assertNull(suggested("2027-03-28", orthodox))
        assertEquals(Festive.EASTER, suggested("2027-05-02", orthodox))
        val western = FestiveChoice(easter = Easter.WESTERN)
        assertEquals(Festive.EASTER, suggested("2027-03-28", western))
        assertNull(suggested("2027-05-02", western))
    }

    @ParameterizedTest
    @CsvSource(
        "2026-05-31,CY,",
        "2026-06-01,CY,SUMMER",
        "2026-08-31,CY,SUMMER",
        "2026-09-01,CY,",
        "2026-07-01,'',SUMMER",
        "2026-07-01,AU,",
        "2026-11-30,AU,",
        "2026-02-28,AU,SUMMER",
        "2026-03-01,AU,",
        "2026-12-24,AU,CHRISTMAS",
        "2026-01-07,AU,SUMMER",
    )
    fun `summer follows the phone's region`(
        date: String,
        country: String,
        touch: Festive?,
    ) = assertEquals(touch, suggested(date, country = country))

    @Test
    fun `a touch the family turned off is never suggested, and gives way to another`() {
        assertNull(suggested("2026-12-24", FestiveChoice(off = setOf(Festive.CHRISTMAS))))
        val noBirthday = FestiveChoice(off = setOf(Festive.BIRTHDAY))
        assertEquals(Festive.CHRISTMAS, suggested("2026-12-19", noBirthday, born = LocalDate.of(2025, 12, 19)))
        assertNull(suggested("2027-05-02", FestiveChoice(off = setOf(Festive.EASTER))))
        assertNull(suggested("2026-07-01", FestiveChoice(off = setOf(Festive.SUMMER))))
    }

    @Test
    fun `a switch adds and removes a touch`() {
        val off = FestiveChoice().turn(Festive.SUMMER, on = false)
        assertEquals(setOf(Festive.SUMMER), off.off)
        assertEquals(FestiveChoice(), off.turn(Festive.SUMMER, on = true))
    }

    @Test
    fun `the family's answers are read as they are saved`() {
        val choice = FestiveChoice(setOf(Festive.SUMMER, Festive.EASTER), Easter.WESTERN)
        assertEquals("""["easter","summer"]""", choice.offKeys())
        assertEquals(choice, festiveChoice("""["easter","summer"]""", "western"))
        assertEquals("[]", FestiveChoice().offKeys())
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "[]", "not json", "{}", "[1]", """["carnival"]"""])
    fun `answers this version cannot read leave everything on`(off: String) {
        assertEquals(FestiveChoice(), festiveChoice(off, "lunar"))
    }

    @Test
    fun `answers never given leave everything on`() = assertEquals(FestiveChoice(), festiveChoice(null, null))

    @Test
    fun `a touch is found by the key it is saved as`() {
        assertEquals(
            listOf("birthday", "christmas", "easter", "summer"),
            Festive.entries.map { it.key },
        )
        assertEquals(Festive.EASTER, Festive.of("easter"))
        assertNull(Festive.of("carnival"))
        assertNull(Festive.of(null))
    }

    @Test
    fun `the form offers none, the one chosen and the one suggested, and the rest on request`() {
        assertEquals(listOf(null, Festive.CHRISTMAS), festiveOffers(null, Festive.CHRISTMAS, all = false))
        val offers = festiveOffers(Festive.SUMMER, Festive.EASTER, all = false)
        assertEquals(listOf(null, Festive.EASTER, Festive.SUMMER), offers)
        assertEquals(listOf(null), festiveOffers(null, null, all = false))
        assertEquals(listOf(null) + Festive.entries, festiveOffers(null, Festive.CHRISTMAS, all = true))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `the family's answers are saved on its baby`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = SavedFestive()
            val settings = FestiveSettings(MutableStateFlow(family), backgroundScope, table)
            settings.turn(Festive.SUMMER, on = false)
            settings.keep(Easter.ORTHODOX)
            settings.keep(null)
            // Each answer writes its own column only, so it cannot undo one the other parent gave meanwhile.
            assertEquals(
                listOf("child off [\"summer\"]", "child easter orthodox", "child easter null"),
                table.writes,
            )
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `two switches turned one right after the other are both kept`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = SavedFestive()
            val settings = FestiveSettings(MutableStateFlow(family), backgroundScope, table)
            settings.turn(Festive.BIRTHDAY, on = false)
            settings.turn(Festive.SUMMER, on = false)
            assertEquals("""["birthday","summer"]""", table.off)
            settings.turn(Festive.BIRTHDAY, on = true)
            assertEquals("""["summer"]""", table.off)
        }

    private val family =
        object : LogContext {
            override val authorId = "me"
            override val familyId = "fam"
            override val childId = "child"

            override fun nameOf(userId: String) = "Sam"
        }

    /** The baby's row as the phone's database keeps it. */
    private class SavedFestive : FestiveTable {
        var off: String? = null
        val writes = mutableListOf<String>()

        override suspend fun off(childId: String) = off

        override suspend fun saveOff(
            childId: String,
            off: String,
        ) {
            this.off = off
            writes += "$childId off $off"
        }

        override suspend fun saveEaster(
            childId: String,
            easter: String?,
        ) {
            writes += "$childId easter $easter"
        }
    }
}
