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
        assertEquals(emptyList<Reminder>(), prefs.pending())
        assertNull(prefs.lastSynced())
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
    fun `pending reminders are kept in order until replaced`() {
        val prefs = ReminderPrefs(store)
        val pending = listOf(Reminder(NAPPY, at(8, 30), at(11, 30)), Reminder(FORGOT_NAPPY, at(8, 30), at(14, 30)))
        prefs.savePending(pending)
        assertEquals(pending, ReminderPrefs(store).pending())
        prefs.savePending(emptyList())
        assertEquals(emptyList<Reminder>(), ReminderPrefs(store).pending())
    }

    @Test
    fun `the last sync time is kept`() {
        val prefs = ReminderPrefs(store)
        prefs.saveLastSynced(at(14, 2))
        assertEquals(at(14, 2), ReminderPrefs(store).lastSynced())
        prefs.saveLastSynced(null)
        assertNull(ReminderPrefs(store).lastSynced())
    }

    @Test
    fun `clearing forgets settings, shown and pending reminders and the sync time`() {
        val prefs = ReminderPrefs(store)
        prefs.save(everything)
        prefs.markShown(Reminder(FEED, at(9), at(12)))
        prefs.savePending(listOf(Reminder(NAPPY, at(9), at(12))))
        prefs.saveLastSynced(at(9))
        prefs.clear()
        assertEquals(ReminderSettings(), prefs.settings.value)
        val reopened = ReminderPrefs(store)
        assertEquals(ReminderSettings(), reopened.settings.value)
        assertEquals(emptySet<Pair<ReminderKind, java.time.LocalDateTime>>(), reopened.shown())
        assertEquals(emptyList<Reminder>(), reopened.pending())
        assertNull(reopened.lastSynced())
    }
}
