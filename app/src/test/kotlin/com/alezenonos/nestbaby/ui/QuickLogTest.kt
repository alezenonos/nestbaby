package com.alezenonos.nestbaby.ui

import androidx.compose.material3.SnackbarHostState
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.FeedTimer
import com.alezenonos.nestbaby.logbook.InMemoryEntryStore
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.NappyKind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/** One tap saves at once; the message that says so can take it back. */
@OptIn(ExperimentalCoroutinesApi::class)
class QuickLogTest {
    private val store = InMemoryEntryStore(Logbook(emptyList()))
    private val messages = SnackbarHostState()
    private val saved get() =
        store.book.value.entries
            .map { it.id }

    private fun nappy(id: String): Entry {
        val at = LocalDateTime.of(2026, 12, 26, 9, 0)
        return Entry.Nappy(at, "Alex", NappyKind.WET, rash = false, id = id)
    }

    private fun test(body: (QuickLog) -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            body(QuickLog(store, FeedTimer(store), messages, backgroundScope, kinds = null) {})
        }

    @Test
    fun `an entry is kept unless the parent taps Undo`() =
        test { quick ->
            quick.save(nappy("n1"), "Wet nappy saved")
            assertEquals(listOf("n1"), saved)
            assertEquals("Wet nappy saved", messages.currentSnackbarData?.visuals?.message)
            messages.currentSnackbarData?.dismiss()
            assertEquals(listOf("n1"), saved)

            quick.save(nappy("n2"), "Wet nappy saved")
            assertEquals("Undo", messages.currentSnackbarData?.visuals?.actionLabel)
            messages.currentSnackbarData?.performAction()
            assertEquals(listOf("n1"), saved)
        }

    @Test
    fun `the news about a second entry takes the place of the first, whose Undo is gone`() =
        test { quick ->
            quick.save(nappy("n1"), "first")
            quick.save(nappy("n2"), "second")
            assertEquals("second", messages.currentSnackbarData?.visuals?.message)
            messages.currentSnackbarData?.performAction()
            assertEquals(listOf("n1"), saved)
        }
}
