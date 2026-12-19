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
    fun `only entry refusals get a message`() {
        assertNull(refusalMessage(RejectedChange(table = "memory", id = "m1", errorCode = "23514")))
    }
}
