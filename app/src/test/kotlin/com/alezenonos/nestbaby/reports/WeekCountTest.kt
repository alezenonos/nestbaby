package com.alezenonos.nestbaby.reports

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.sampleLogbook
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class WeekCountTest {
    private val monday = LocalDate.of(2027, 1, 11)
    private val empty = WeekCount.of(monday)
    private val sample = sampleLogbook(LocalDateTime.of(2027, 1, 14, 12, 0)).entries

    private fun daysOpened(count: Int) = (0L until count).fold(empty) { week, day -> week.opened(monday.plusDays(day)) }

    @Test
    fun `a week begins on its Monday`() {
        assertEquals(monday, WeekCount.of(LocalDate.of(2027, 1, 11)).monday)
        assertEquals(monday, WeekCount.of(LocalDate.of(2027, 1, 17)).monday)
        assertEquals(LocalDate.of(2027, 1, 18), WeekCount.of(LocalDate.of(2027, 1, 18)).monday)
    }

    @Test
    fun `days opened are told roughly`() {
        val told = listOf(1, 2, 3, 5, 6, 7).map { daysOpened(it).daysText }
        assertEquals(listOf("1 to 2", "1 to 2", "3 to 5", "3 to 5", "6 to 7", "6 to 7"), told)
    }

    @Test
    fun `opening twice on one day counts once`() {
        assertEquals(
            1,
            empty
                .opened(monday)
                .opened(monday)
                .days.size,
        )
    }

    @Test
    fun `entries saved are told roughly`() {
        val told = listOf(0, 1, 10, 11, 50, 51).map { empty.copy(entries = it).entriesText }
        assertEquals(listOf("none", "1 to 10", "1 to 10", "11 to 50", "11 to 50", "more than 50"), told)
    }

    @Test
    fun `sync problems and unsaved forms are told roughly`() {
        val problems = listOf(0, 1, 3, 4).map { empty.copy(problems = it).problemsText }
        assertEquals(listOf("none", "a few", "a few", "many"), problems)
        val left = (1..4).fold(empty) { week, _ -> week.left(Part.NAPPIES) }
        assertEquals("many", left.leftText(Part.NAPPIES))
        assertEquals("a few", empty.left(Part.NAPPIES).left(Part.NAPPIES).leftText(Part.NAPPIES))
        assertEquals("none", left.leftText(Part.FEEDING))
        assertEquals("a few", empty.problem().problemsText)
        assertEquals("many", (1..4).fold(empty) { week, _ -> week.problem() }.problemsText)
    }

    @Test
    fun `a saved entry counts under its part`() {
        val feed = sample.first { it is Entry.Bottle }
        val nappy = sample.first { it is Entry.Nappy }
        val week = empty.saved(feed).saved(nappy)
        assertEquals(2, week.entries)
        assertEquals(setOf(Part.FEEDING, Part.NAPPIES), week.used)
    }

    @Test
    fun `a medicine is counted but never named`() {
        val medicine = sample.first { it is Entry.Medicine }
        assertNull(partOf(medicine))
        val week = empty.saved(medicine)
        assertEquals(1, week.entries)
        assertEquals(emptySet<Part>(), week.used)
    }

    @Test
    fun `a count is read back as it was kept`() {
        val week =
            daysOpened(3)
                .saved(sample.first { it is Entry.Nappy })
                .used(Part.COPY)
                .left(Part.GROWTH)
                .left(Part.GROWTH)
                .left(Part.FEEDING)
                .problem()
        assertEquals(week, WeekCount.read(week.text()))
        assertEquals(empty, WeekCount.read(empty.text()))
    }
}
