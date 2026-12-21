package com.alezenonos.nestbaby.logbook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

// Issue #74: an empty Timeline said nothing. It says what is missing and how to add it.
class EmptyTimelineTest {
    @Test
    fun `with nothing logged at all, the Timeline says so and points to the + button`() {
        assertEquals("Nothing logged yet. Tap + to log a feed, nappy or medicine.", emptyTimelineText(null))
    }

    @Test
    fun `an empty filter names what it holds`() {
        assertEquals("No feeds yet. Tap + to log one.", emptyTimelineText(Category.FEED))
        assertEquals("No nappies yet. Tap + to log one.", emptyTimelineText(Category.NAPPY))
        assertEquals("No health entries yet. Tap + to log one.", emptyTimelineText(Category.HEALTH))
    }
}
