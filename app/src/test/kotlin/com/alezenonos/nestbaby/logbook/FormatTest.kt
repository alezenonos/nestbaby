package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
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
    fun `dates read day first`() {
        assertEquals("18-12-2026", dateText(LocalDate.of(2026, 12, 18)))
    }

    @Test
    fun `times use the 24 hour clock`() {
        assertEquals("09:05", timeText(LocalDateTime.of(2026, 12, 18, 9, 5)))
    }

    @Test
    fun `age is in whole weeks`() {
        assertEquals("9 weeks old", ageText(born = LocalDate.of(2026, 10, 16), today = LocalDate.of(2026, 12, 18)))
        assertEquals("1 week old", ageText(born = LocalDate.of(2026, 12, 10), today = LocalDate.of(2026, 12, 18)))
        assertEquals("3 days old", ageText(born = LocalDate.of(2026, 12, 15), today = LocalDate.of(2026, 12, 18)))
        assertEquals("1 day old", ageText(born = LocalDate.of(2026, 12, 17), today = LocalDate.of(2026, 12, 18)))
    }

    @Test
    fun `a form's time says today, or gives the date`() {
        val today = LocalDate.of(2026, 12, 18)
        assertEquals("Today, 14:05", whenText(today.atTime(14, 5), today))
        assertEquals("17-12-2026, 09:30", whenText(LocalDate.of(2026, 12, 17).atTime(9, 30), today))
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
}
