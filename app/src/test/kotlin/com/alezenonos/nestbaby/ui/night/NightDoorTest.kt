package com.alezenonos.nestbaby.ui.night

import com.alezenonos.nestbaby.night.NightStage
import com.alezenonos.nestbaby.night.NightVisit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/** The night screen as the app comes and goes: it opens again after the app was away, and only then. */
class NightDoorTest {
    private fun at(
        hour: Int,
        minute: Int = 0,
    ): LocalDateTime = LocalDateTime.of(2026, 12, 25, hour, minute)

    @Test
    fun `closed, it stays closed when the phone is only turned`() {
        val door = NightDoor(NightVisit(at(2)))
        door.close()
        door.enter(at(2, 5))
        assertFalse(door.visit.shows(at(2, 5)))
    }

    @Test
    fun `closed, it opens again once the app was away`() {
        val door = NightDoor(NightVisit(at(2)))
        door.close()
        door.leave()
        door.enter(at(4))
        assertTrue(door.visit.shows(at(4)))
        assertEquals(at(4), door.visit.opened)
    }

    @Test
    fun `being away counts once, so turning the phone later does not reopen it`() {
        val door = NightDoor(NightVisit(at(2)))
        door.leave()
        door.enter(at(4))
        door.close()
        door.enter(at(4, 5))
        assertFalse(door.visit.shows(at(4, 5)))
        assertEquals(at(4), door.visit.opened)
    }

    /** As when a tapped reminder closes it on the way in. */
    @Test
    fun `closed while the app was away, it stays closed on the way in`() {
        val door = NightDoor(NightVisit(at(2)))
        door.leave()
        door.close()
        door.enter(at(4))
        assertFalse(door.visit.shows(at(4)))
    }

    @Test
    fun `a tap goes to its step, and counts from then`() {
        val door = NightDoor(NightVisit(at(2)))
        door.go(NightStage.THEN, at(2, 10))
        assertEquals(NightVisit(at(2), stage = NightStage.THEN, tapped = at(2, 10)), door.visit)
    }
}
