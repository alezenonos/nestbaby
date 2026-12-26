package com.alezenonos.nestbaby.look

import com.alezenonos.nestbaby.reminders.MemoryKeyValues
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.LocalTime

// Expected values follow the approved plan: the screen looks as the phone does until the parent chooses
// otherwise, and "Dark at night" runs from 19:00 to 07:00 until they change the hours.
class ScreenPrefsTest {
    private val phone = MemoryKeyValues()
    private val noon = LocalTime.NOON

    @Test
    fun `at first the screen looks as the phone does`() {
        val settings = ScreenPrefs(phone).settings.value
        assertEquals(ScreenChoice.PHONE, settings.choice)
        assertTrue(settings.isDark(phoneIsDark = true, at = noon))
        assertFalse(settings.isDark(phoneIsDark = false, at = noon))
    }

    @Test
    fun `always light and always dark ignore the phone and the time`() {
        val light = ScreenSettings(ScreenChoice.LIGHT)
        val dark = ScreenSettings(ScreenChoice.DARK)
        assertFalse(light.isDark(phoneIsDark = true, at = LocalTime.of(3, 0)))
        assertTrue(dark.isDark(phoneIsDark = false, at = noon))
    }

    @ParameterizedTest
    @CsvSource("18:59, false", "19:00, true", "00:00, true", "06:59, true", "07:00, false", "12:00, false")
    fun `dark at night runs from seven in the evening to seven in the morning`(
        at: LocalTime,
        dark: Boolean,
    ) {
        assertEquals(dark, ScreenSettings(ScreenChoice.NIGHT).isDark(phoneIsDark = !dark, at = at))
    }

    @Test
    fun `the night can start after midnight`() {
        val settings = ScreenSettings(ScreenChoice.NIGHT, LocalTime.of(1, 0), LocalTime.of(5, 30))
        assertFalse(settings.isDark(phoneIsDark = false, at = LocalTime.of(0, 59)))
        assertTrue(settings.isDark(phoneIsDark = false, at = LocalTime.of(1, 0)))
        assertFalse(settings.isDark(phoneIsDark = false, at = LocalTime.of(5, 30)))
    }

    @Test
    fun `the choice and the hours are there after the app restarts`() {
        val chosen = ScreenSettings(ScreenChoice.NIGHT, LocalTime.of(20, 30), LocalTime.of(6, 0))
        val prefs = ScreenPrefs(phone)
        prefs.save(chosen)
        assertEquals(chosen, prefs.settings.value)
        assertEquals(chosen, ScreenPrefs(phone).settings.value)
    }

    @Test
    fun `a saved choice this version does not know is the phone's own`() {
        phone.put("screen", "SEPIA")
        assertEquals(ScreenSettings(), ScreenPrefs(phone).settings.value)
    }

    @Test
    fun `the row on the Family tab says what is chosen`() {
        assertEquals("Same as the phone", ScreenSettings().summary)
        assertEquals("Always light", ScreenSettings(ScreenChoice.LIGHT).summary)
        assertEquals("Always dark", ScreenSettings(ScreenChoice.DARK).summary)
        assertEquals("Dark at night, 19:00 to 07:00", ScreenSettings(ScreenChoice.NIGHT).summary)
    }

    @Test
    fun `the app opens on a dark screen whenever it could be night, so it never flashes white`() {
        assertEquals(null, ScreenSettings(ScreenChoice.PHONE).opensDark)
        assertEquals(false, ScreenSettings(ScreenChoice.LIGHT).opensDark)
        assertEquals(true, ScreenSettings(ScreenChoice.DARK).opensDark)
        assertEquals(true, ScreenSettings(ScreenChoice.NIGHT).opensDark)
    }
}
