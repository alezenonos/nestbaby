package com.alezenonos.nestbaby.sync

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RejectedChangesTest {
    @Test
    fun `tells a listener about each rejected change`() =
        runTest(UnconfinedTestDispatcher()) {
            val changes = RejectedChanges()
            var heard: RejectedChange? = null
            val listener = launch { heard = changes.events.first() }

            val rejected = RejectedChange(table = "entry", id = "e1", errorCode = "23514")
            changes.report(rejected)
            listener.join()

            assertEquals(rejected, heard)
        }

    @Test
    fun `keeps a rejection reported while nobody listens`() =
        runTest {
            val changes = RejectedChanges()
            val rejected = RejectedChange(table = "memory", id = "m1", errorCode = "42501")
            changes.report(rejected)

            assertEquals(rejected, changes.events.first())
        }
}
