package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class FormatTest {
    @Test
    fun `a gap under an hour shows minutes only`() {
        assertEquals("5 min", gapText(minutes = 5))
    }

    @Test
    fun `a gap over an hour shows hours and minutes`() {
        assertEquals("1 h 10 min", gapText(minutes = 70))
    }

    @Test
    fun `a whole number of hours drops the minutes`() {
        assertEquals("2 h", gapText(minutes = 120))
    }

    @Test
    fun `the timer shows minutes and seconds`() {
        assertEquals("12:34", timerText(seconds = 754))
        assertEquals("0:05", timerText(seconds = 5))
    }

    @Test
    fun `the timer adds hours once a feed passes an hour`() {
        assertEquals("1:02:05", timerText(seconds = 3725))
    }

    @Test
    fun `dates read year first, so day and month cannot be mixed up`() {
        assertEquals("2026-02-01", dateText(LocalDate.of(2026, 2, 1)))
    }

    @Test
    fun `times use the 24 hour clock`() {
        assertEquals("09:05", timeText(LocalDateTime.of(2026, 12, 18, 9, 5)))
    }

    @Test
    fun `from the first birthday the age is in years, with what has passed since`() {
        val born = LocalDate.of(2025, 11, 3)
        val ages =
            listOf(
                LocalDate.of(2026, 11, 2) to "52 weeks old",
                LocalDate.of(2026, 11, 3) to "1 year old",
                LocalDate.of(2026, 11, 4) to "1 year and 1 day old",
                LocalDate.of(2026, 11, 9) to "1 year and 6 days old",
                LocalDate.of(2026, 11, 10) to "1 year and 1 week old",
                LocalDate.of(2026, 12, 2) to "1 year and 4 weeks old",
                LocalDate.of(2026, 12, 3) to "1 year and 1 month old",
                LocalDate.of(2027, 11, 2) to "1 year and 11 months old",
                LocalDate.of(2027, 11, 3) to "2 years old",
                LocalDate.of(2027, 11, 17) to "2 years and 2 weeks old",
            )
        assertEquals(ages.map { it.second }, ages.map { (today, _) -> ageText(born, today) })
    }

    @Test
    fun `age is in whole weeks`() {
        assertEquals("9 weeks old", ageText(born = LocalDate.of(2026, 10, 16), today = LocalDate.of(2026, 12, 18)))
        assertEquals("1 week old", ageText(born = LocalDate.of(2026, 12, 10), today = LocalDate.of(2026, 12, 18)))
        assertEquals("3 days old", ageText(born = LocalDate.of(2026, 12, 15), today = LocalDate.of(2026, 12, 18)))
        assertEquals("1 day old", ageText(born = LocalDate.of(2026, 12, 17), today = LocalDate.of(2026, 12, 18)))
    }

    @Test
    fun `a day reads today, yesterday or its date`() {
        val today = LocalDate.of(2026, 12, 18)
        assertEquals("Today", dayText(today, today))
        assertEquals("Yesterday", dayText(LocalDate.of(2026, 12, 17), today))
        assertEquals("2026-12-16", dayText(LocalDate.of(2026, 12, 16), today))
    }

    // Issue 101, with its own example: fed at 23:50, looked at 00:30.
    @Test
    fun `the last feed says how long ago it was, whichever day it was on`() {
        val now = LocalDate.of(2026, 12, 19).atTime(0, 30)
        assertEquals("Last 40 min ago", lastFeedText(LocalDate.of(2026, 12, 18).atTime(23, 50), now))
        assertEquals("Last 24 h 30 min ago", lastFeedText(LocalDate.of(2026, 12, 18).atTime(0, 0), now))
        assertEquals("Last on 2026-12-17", lastFeedText(LocalDate.of(2026, 12, 17).atTime(23, 59), now))
        assertEquals("None yet", lastFeedText(null, now))
    }

    @Test
    fun `a feed logged a little ahead of the clock was just now`() {
        val now = LocalDate.of(2026, 12, 19).atTime(12, 0)
        assertEquals("Last 0 min ago", lastFeedText(now.plusMinutes(10), now))
    }

    @Test
    fun `C3 a time picked after midnight for a dose before midnight lands on the day before`() {
        val now = LocalDate.of(2026, 12, 19).atTime(0, 10)
        assertEquals(LocalDate.of(2026, 12, 18).atTime(23, 50), timeOnDay(now.toLocalDate(), 23, 50, now))
    }

    @Test
    fun `C3 a time picked a little ahead stays today`() {
        val now = LocalDate.of(2026, 12, 18).atTime(14, 5)
        assertEquals(LocalDate.of(2026, 12, 18).atTime(14, 10), timeOnDay(now.toLocalDate(), 14, 10, now))
        assertEquals(LocalDate.of(2026, 12, 18).atTime(15, 5), timeOnDay(now.toLocalDate(), 15, 5, now))
    }

    @Test
    fun `C3 a time picked on an earlier day keeps that day`() {
        val now = LocalDate.of(2026, 12, 18).atTime(14, 5)
        val old = LocalDate.of(2026, 12, 15).atTime(9, 0)
        assertEquals(LocalDate.of(2026, 12, 15).atTime(22, 30), timeOnDay(old.toLocalDate(), 22, 30, now))
    }

    @Test
    fun `C3 correcting a time that was taken as last night can bring it back to today`() {
        // Codex review on PR 22: at 00:10, 23:50 goes to the day before; correcting it to 00:05 must
        // come back to today, because the form's day stays the day it opened on.
        val now = LocalDate.of(2026, 12, 19).atTime(0, 10)
        val formDay = now.toLocalDate()
        assertEquals(LocalDate.of(2026, 12, 18).atTime(23, 50), timeOnDay(formDay, 23, 50, now))
        assertEquals(LocalDate.of(2026, 12, 19).atTime(0, 5), timeOnDay(formDay, 0, 5, now))
    }

    // Issue 102: Monday's medicine, remembered on Wednesday.
    @Test
    fun `C3 picking an earlier day keeps the time`() {
        val now = LocalDate.of(2026, 12, 23).atTime(9, 0)
        val monday = LocalDate.of(2026, 12, 21)
        assertEquals(monday.atTime(9, 0), onDay(monday, now, now))
        assertEquals(monday.atTime(22, 30), onDay(monday, LocalDate.of(2026, 12, 22).atTime(22, 30), now))
    }

    @Test
    fun `C3 picking today for a time still to come gives now, never the future`() {
        val now = LocalDate.of(2026, 12, 23).atTime(9, 0)
        val lastNight = LocalDate.of(2026, 12, 22).atTime(22, 30)
        assertEquals(now, onDay(now.toLocalDate(), lastNight, now))
        assertEquals(now.plusHours(1), onDay(now.toLocalDate(), lastNight.withHour(10).withMinute(0), now))
    }

    @Test
    fun `C3 a time still to come on a day that was picked gives now, not the day before`() {
        val now = LocalDate.of(2026, 12, 23).atTime(9, 0)
        val today = now.toLocalDate()
        assertEquals(now, pickedTime(today, opened = today, 14, 0, now))
        assertEquals(today.minusDays(2).atTime(14, 0), pickedTime(today.minusDays(2), opened = today, 14, 0, now))
        assertEquals(today.minusDays(1).atTime(14, 0), pickedTime(null, opened = today, 14, 0, now))
    }

    // Issue 105.
    @Test
    fun `a time before the birth date is refused with the date, the day itself is not`() {
        val born = LocalDate.of(2026, 10, 16)
        val why = "This is before the birth date, 2026-10-16."
        assertEquals(why, beforeBirth(LocalDate.of(2026, 10, 15).atTime(23, 59), born))
        assertNull(beforeBirth(born.atStartOfDay(), born))
    }
}
