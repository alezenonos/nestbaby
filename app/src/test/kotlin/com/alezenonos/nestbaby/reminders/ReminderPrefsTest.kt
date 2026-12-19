package com.alezenonos.nestbaby.reminders

import com.alezenonos.nestbaby.reminders.ReminderKind.FEED
import com.alezenonos.nestbaby.reminders.ReminderKind.FORGOT_NAPPY
import com.alezenonos.nestbaby.reminders.ReminderKind.NAPPY
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

class ReminderPrefsTest {
    private val day = LocalDate.of(2026, 12, 19)
    private val store = MemoryKeyValues()

    private fun at(
        hour: Int,
        minute: Int = 0,
    ) = day.atTime(hour, minute)

    private val everything =
        ReminderSettings(
            feedAfter = Duration.ofMinutes(150),
            nappyAfter = Duration.ofHours(3),
            forgotAfter = Duration.ofHours(6),
            quiet = QuietHours(LocalTime.of(22, 0), LocalTime.of(7, 0)),
        )

    @Test
    fun `everything starts off`() {
        val prefs = ReminderPrefs(store)
        assertEquals(ReminderSettings(), prefs.settings.value)
        assertEquals(emptySet<Pair<ReminderKind, java.time.LocalDateTime>>(), prefs.shown())
        assertNull(prefs.next())
    }

    @Test
    fun `saved settings come back after the app restarts`() {
        ReminderPrefs(store).save(everything)
        assertEquals(everything, ReminderPrefs(store).settings.value)
    }

    @Test
    fun `saving updates the settings flow at once`() {
        val prefs = ReminderPrefs(store)
        prefs.save(everything)
        assertEquals(everything, prefs.settings.value)
    }

    @Test
    fun `switching a reminder off is kept`() {
        val prefs = ReminderPrefs(store)
        prefs.save(everything)
        prefs.save(everything.copy(nappyAfter = null, quiet = null))
        assertEquals(everything.copy(nappyAfter = null, quiet = null), ReminderPrefs(store).settings.value)
    }

    @Test
    fun `only the latest shown gap of each kind is kept`() {
        val prefs = ReminderPrefs(store)
        prefs.markShown(Reminder(FEED, at(9), at(12)))
        prefs.markShown(Reminder(FEED, at(11), at(14)))
        prefs.markShown(Reminder(NAPPY, at(8, 30), at(11, 30)))
        assertEquals(setOf(FEED to at(11), NAPPY to at(8, 30)), ReminderPrefs(store).shown())
    }

    @Test
    fun `the next reminder is kept until replaced or cleared`() {
        val prefs = ReminderPrefs(store)
        val next = Reminder(FORGOT_NAPPY, at(8, 30), at(14, 30))
        prefs.saveNext(next)
        assertEquals(next, ReminderPrefs(store).next())
        prefs.saveNext(null)
        assertNull(ReminderPrefs(store).next())
    }

    @Test
    fun `clearing forgets settings, shown reminders and the next one`() {
        val prefs = ReminderPrefs(store)
        prefs.save(everything)
        prefs.markShown(Reminder(FEED, at(9), at(12)))
        prefs.saveNext(Reminder(NAPPY, at(9), at(12)))
        prefs.clear()
        assertEquals(ReminderSettings(), prefs.settings.value)
        val reopened = ReminderPrefs(store)
        assertEquals(ReminderSettings(), reopened.settings.value)
        assertEquals(emptySet<Pair<ReminderKind, java.time.LocalDateTime>>(), reopened.shown())
        assertNull(reopened.next())
    }
}
