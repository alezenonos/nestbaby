package com.alezenonos.nestbaby.photos

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PhotoDraftTest {
    private fun saved(count: Int) = (1..count).map { Photo("p$it", "m1") }

    @Test
    fun `a memory takes three photos, counting the saved ones left on it`() {
        assertEquals(3, PhotoDraft().room(emptyList()))
        assertEquals(1, PhotoDraft(picked = listOf("a")).room(saved(1)))
        assertEquals(1, PhotoDraft(removed = setOf("p1")).room(saved(3)))
        // Both parents added at the same moment: over the limit, and simply full.
        assertEquals(0, PhotoDraft().room(saved(7)))
    }

    @Test
    fun `picking adds what fits, each photo once`() {
        val draft = PhotoDraft(picked = listOf("a")).pick(listOf("a", "b", "c", "d"), saved(0))
        assertEquals(listOf("a", "b", "c"), draft.picked)
    }

    @Test
    fun `a photo comes off, picked or saved`() {
        val draft = PhotoDraft(picked = listOf("a", "b")).unpick("a").remove("p2")
        assertEquals(listOf("b"), draft.picked)
        assertEquals(listOf("p1", "p3"), draft.left(saved(3)).map { it.id })
    }
}
