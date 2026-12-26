package com.alezenonos.nestbaby.logbook

import com.alezenonos.nestbaby.sync.RejectedChange
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class RefusalsTest {
    @Test
    fun `an entry refusal gets the message`() {
        assertEquals(
            "A change couldn't be saved. It has been undone on this phone.",
            refusalMessage(RejectedChange(table = "entry", id = "e1", errorCode = "23514")),
        )
    }

    @Test
    fun `a memory refusal gets the message`() {
        assertEquals(
            "A change couldn't be saved. It has been undone on this phone.",
            refusalMessage(RejectedChange(table = "memory", id = "m1", errorCode = "23514")),
        )
    }

    @Test
    fun `an import refusal gets the message`() {
        assertEquals(
            "A change couldn't be saved. It has been undone on this phone.",
            refusalMessage(RejectedChange(table = "import_batch", id = "i1", errorCode = "42501")),
        )
    }

    @Test
    fun `a refused change to the baby gets the message`() {
        assertEquals(
            "A change couldn't be saved. It has been undone on this phone.",
            refusalMessage(RejectedChange(table = "child", id = "c1", errorCode = "23514")),
        )
    }

    @Test
    fun `a refused change to the health profile gets the message`() {
        assertEquals(
            "A change couldn't be saved. It has been undone on this phone.",
            refusalMessage(RejectedChange(table = "health_item", id = "h1", errorCode = "23514")),
        )
    }

    @Test
    fun `a refused change to the night plan or a night's answer gets the message`() {
        listOf("night_plan", "night_rating").forEach { table ->
            assertEquals(
                "A change couldn't be saved. It has been undone on this phone.",
                refusalMessage(RejectedChange(table = table, id = "n1", errorCode = "23514")),
            )
        }
    }

    @Test
    fun `a photo refusal gets the message`() {
        assertEquals(
            "A change couldn't be saved. It has been undone on this phone.",
            refusalMessage(RejectedChange(table = "photo", id = "p1", errorCode = "23503")),
        )
    }

    @Test
    fun `a photo too many says why it is gone and where the picture still is`() {
        assertEquals(
            "A photo wasn't added: a memory can have up to 3 photos, and a nappy 1. " +
                "If you picked it from this phone, it is still there. If you took it in the app, it is gone.",
            refusalMessage(RejectedChange(table = "photo", id = "p1", errorCode = "23514")),
        )
    }

    @Test
    fun `other tables' refusals get no message`() {
        assertNull(refusalMessage(RejectedChange(table = "family_member", id = "f1", errorCode = "42501")))
    }
}
