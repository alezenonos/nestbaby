package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.LocalDate

/** Design, Album: a memory says how old the baby was, and the list goes month by month. */
class AlbumTest {
    private val born = LocalDate.of(2025, 12, 19)
    private val today = LocalDate.of(2026, 12, 25)

    private fun on(date: String) = Memory("On $date", LocalDate.parse(date), YOU, id = date)

    private fun album(
        vararg dates: String,
        today: LocalDate = this.today,
    ) = dates.map(::on).album("Mia", born, today)

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = [
            "2025-12-19 | The day of birth",
            "2025-12-20 | 1 day old",
            "2025-12-25 | 6 days old",
            "2025-12-26 | 1 week old",
            "2026-01-18 | 4 weeks old",
            "2026-01-19 | 1 month old",
            "2026-02-18 | 1 month old",
            "2026-12-18 | 11 months old",
            "2026-12-19 | 1 year old",
            "2026-12-20 | 1 year and 1 day old",
            "2026-12-25 | 1 year and 6 days old",
            "2026-12-26 | 1 year and 1 week old",
            "2027-01-18 | 1 year and 4 weeks old",
            "2027-01-19 | 1 year and 1 month old",
            "2027-12-18 | 1 year and 11 months old",
            "2027-12-19 | 2 years old",
            "2028-11-30 | 2 years and 11 months old",
        ],
    )
    fun `a memory says how old the baby was`(
        date: String,
        age: String,
    ) = assertEquals(age, ageAt(born, LocalDate.parse(date)))

    @Test
    fun `a memory's place in the album counts the headings, and the first of a month shows its heading`() {
        fun on(day: String) = Memory("One", LocalDate.parse(day), YOU, id = day)
        val months =
            listOf(on("2026-12-12"), on("2026-12-02"), on("2026-11-20"), on("2026-11-01"))
                .album("Mia", LocalDate.of(2025, 12, 19), LocalDate.of(2026, 12, 20))
        // December, 12, 2, November, 20, 1.
        assertEquals(0, months.placeOf("2026-12-12"))
        assertEquals(2, months.placeOf("2026-12-02"))
        assertEquals(3, months.placeOf("2026-11-20"))
        assertEquals(5, months.placeOf("2026-11-01"))
        assertNull(months.placeOf("another"))
    }

    @Test
    fun `a memory from before the birth says no age`() = assertNull(ageAt(born, born.minusDays(1)))

    @Test
    fun `memories are grouped by month, newest month first, in the order they came`() {
        val months = album("2026-12-12", "2026-12-02", "2026-11-20")
        assertEquals(listOf("December", "November"), months.map { it.title })
        val shown = months.map { month -> month.memories.map { it.id } }
        assertEquals(listOf(listOf("2026-12-12", "2026-12-02"), listOf("2026-11-20")), shown)
    }

    @Test
    fun `a month of another year says which`() =
        assertEquals(listOf("December", "December 2025"), album("2026-12-01", "2025-12-20").map { it.title })

    @Test
    fun `the month of a birthday says so`() = assertEquals("Mia turned 1", album("2026-12-20").single().age)

    @Test
    fun `a birthday still to come this month is not announced`() =
        assertEquals("11 months", album("2026-12-02", today = LocalDate.of(2026, 12, 18)).single().age)

    @Test
    fun `a birthday today is announced`() =
        assertEquals("Mia turned 1", album("2026-12-02", today = LocalDate.of(2026, 12, 19)).single().age)

    @Test
    fun `the month of birth says the baby was born`() = assertEquals("Mia was born", album("2025-12-20").single().age)

    @Test
    fun `any other month says how old the baby got in it`() =
        assertEquals(listOf("11 months", "1 month"), album("2026-11-02", "2026-01-05").map { it.age })

    @Test
    fun `this month says how old the baby is so far`() =
        assertEquals("4 weeks", album("2026-01-05", today = LocalDate.of(2026, 1, 18)).single().age)

    @Test
    fun `a month before the birth says no age`() = assertNull(album("2025-11-30").single().age)

    @Test
    fun `the one before is the next older memory`() {
        val all = listOf(on("2026-12-12"), on("2026-12-02"), on("2026-11-20"))
        assertEquals("2026-12-02", all.before(all[0])?.id)
        assertEquals("2026-11-20", all.before(all[1])?.id)
        assertNull(all.before(all[2]))
        assertNull(all.before(on("2020-01-01")))
    }

    @Test
    fun `a memory's page says its whole date`() {
        assertEquals("Saturday 19 December 2026", longDateText(LocalDate.of(2026, 12, 19)))
    }
}
