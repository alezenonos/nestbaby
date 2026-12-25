package com.alezenonos.nestbaby.quicklog

import com.alezenonos.nestbaby.reminders.MemoryKeyValues
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

// Expected values follow the quick buttons design: everything is on at first, a choice stays on this phone
// until sign-out, and the last kind left on cannot be switched off.
class SheetKindsTest {
    private val phone = MemoryKeyValues()

    @Test
    fun `everything is on at first`() {
        assertEquals(emptySet<LogKind>(), SheetKinds(phone).hidden.value)
    }

    @Test
    fun `a kind switched off stays off after the app restarts, and can be switched back on`() {
        SheetKinds(phone).turn(LogKind.SOLIDS, on = false)
        val kinds = SheetKinds(phone)
        assertEquals(setOf(LogKind.SOLIDS), kinds.hidden.value)
        kinds.turn(LogKind.GROWTH, on = false)
        assertEquals(setOf(LogKind.SOLIDS, LogKind.GROWTH), kinds.hidden.value)
        assertEquals(kinds.hidden.value, SheetKinds(phone).hidden.value)
        kinds.turn(LogKind.SOLIDS, on = true)
        assertEquals(setOf(LogKind.GROWTH), SheetKinds(phone).hidden.value)
    }

    @Test
    fun `signing out switches everything back on`() {
        val kinds = SheetKinds(phone)
        kinds.turn(LogKind.SOLIDS, on = false)
        kinds.clear()
        assertEquals(emptySet<LogKind>(), kinds.hidden.value)
        assertEquals(emptySet<LogKind>(), SheetKinds(phone).hidden.value)
    }

    @Test
    fun `a saved name this version does not know is ignored`() {
        SheetKinds(phone).turn(LogKind.SOLIDS, on = false)
        val key = "hidden_kinds"
        phone.put(key, phone.get(key) + ",SLEEP")
        assertEquals(setOf(LogKind.SOLIDS), SheetKinds(phone).hidden.value)
    }

    @Test
    fun `only the last kind left on cannot be switched off`() {
        val offered = listOf(LogKind.BOTTLE, LogKind.NAPPY, LogKind.SOLIDS)
        assertTrue(canTurnOff(LogKind.BOTTLE, offered, hidden = setOf(LogKind.SOLIDS)))
        assertFalse(canTurnOff(LogKind.BOTTLE, offered, hidden = setOf(LogKind.SOLIDS, LogKind.NAPPY)))
    }
}
