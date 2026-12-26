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
import java.time.ZoneId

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
        val prefs = ReminderPrefs(store) { nicosia }
        assertEquals(ReminderSettings(), prefs.settings.value)
        assertEquals(emptySet<Pair<ReminderKind, java.time.Instant>>(), prefs.shown())
        assertEquals(emptyList<Reminder>(), prefs.pending())
        assertNull(prefs.lastSynced())
    }

    @Test
    fun `saved settings come back after the app restarts`() {
        ReminderPrefs(store) { nicosia }.save(everything)
        assertEquals(everything, ReminderPrefs(store) { nicosia }.settings.value)
    }

    @Test
    fun `saving updates the settings flow at once`() {
        val prefs = ReminderPrefs(store) { nicosia }
        prefs.save(everything)
        assertEquals(everything, prefs.settings.value)
    }

    @Test
    fun `switching a reminder off is kept`() {
        val prefs = ReminderPrefs(store) { nicosia }
        prefs.save(everything)
        prefs.save(everything.copy(nappyAfter = null, quiet = null))
        assertEquals(everything.copy(nappyAfter = null, quiet = null), ReminderPrefs(store) { nicosia }.settings.value)
    }

    @Test
    fun `only the latest shown gap of each kind is kept`() {
        val prefs = ReminderPrefs(store) { nicosia }
        prefs.markShown(reminder(FEED, at(9), at(12)))
        prefs.markShown(reminder(FEED, at(11), at(14)))
        prefs.markShown(reminder(NAPPY, at(8, 30), at(11, 30)))
        assertEquals(setOf(FEED to at(11).on(), NAPPY to at(8, 30).on()), ReminderPrefs(store) { nicosia }.shown())
    }

    @Test
    fun `pending reminders are kept in order until replaced`() {
        val prefs = ReminderPrefs(store) { nicosia }
        val pending = listOf(reminder(NAPPY, at(8, 30), at(11, 30)), reminder(FORGOT_NAPPY, at(8, 30), at(14, 30)))
        prefs.savePending(pending)
        assertEquals(pending, ReminderPrefs(store) { nicosia }.pending())
        prefs.savePending(emptyList())
        assertEquals(emptyList<Reminder>(), ReminderPrefs(store) { nicosia }.pending())
    }

    @Test
    fun `the last sync time is kept`() {
        val prefs = ReminderPrefs(store) { nicosia }
        prefs.saveLastSynced(at(14, 2))
        assertEquals(at(14, 2), ReminderPrefs(store) { nicosia }.lastSynced())
        prefs.saveLastSynced(null)
        assertNull(ReminderPrefs(store) { nicosia }.lastSynced())
    }

    @Test
    fun `clearing forgets settings, shown and pending reminders and the sync time`() {
        val prefs = ReminderPrefs(store) { nicosia }
        prefs.save(everything)
        prefs.markShown(reminder(FEED, at(9), at(12)))
        prefs.savePending(listOf(reminder(NAPPY, at(9), at(12))))
        prefs.saveLastSynced(at(9))
        prefs.clear()
        assertEquals(ReminderSettings(), prefs.settings.value)
        val reopened = ReminderPrefs(store) { nicosia }
        assertEquals(ReminderSettings(), reopened.settings.value)
        assertEquals(emptySet<Pair<ReminderKind, java.time.Instant>>(), reopened.shown())
        assertEquals(emptyList<Reminder>(), reopened.pending())
        assertNull(reopened.lastSynced())
    }

    @Test
    fun `saved times follow the phone into a new time zone, as the entries do`() {
        // Entries are kept as moments and shown on the phone's current clock. 12:00 in Nicosia (UTC+2 in
        // winter) is 10:00 in London (UTC+0), so what was saved in Nicosia reads two hours earlier there.
        var zone = ZoneId.of("Asia/Nicosia")
        val prefs = ReminderPrefs(store) { zone }
        prefs.savePending(listOf(reminder(FEED, at(9), at(12))))
        prefs.markShown(reminder(NAPPY, at(8), at(11)))
        prefs.saveLastSynced(at(14))
        zone = ZoneId.of("Europe/London")
        assertEquals(listOf(reminder(FEED, at(7), at(10), zone)), prefs.pending())
        assertEquals(setOf(NAPPY to at(6).on(zone)), prefs.shown())
        assertEquals(at(12), prefs.lastSynced())
    }

    @Test
    fun `times saved before moments were kept still read as they were`() {
        store.put("pending", "FEED|2026-12-19T09:00|2026-12-19T12:00")
        store.put("last_synced", "2026-12-19T14:00")
        val prefs = ReminderPrefs(store) { ZoneId.of("Europe/London") }
        assertEquals(listOf(reminder(FEED, at(9), at(12), ZoneId.of("Europe/London"))), prefs.pending())
        assertEquals(at(14), prefs.lastSynced())
    }
}
