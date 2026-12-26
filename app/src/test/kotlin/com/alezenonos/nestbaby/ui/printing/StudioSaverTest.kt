package com.alezenonos.nestbaby.ui.printing

import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.printing.PrintKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.io.IOException
import java.time.LocalDate

/** Design (2026-12-25-print-studio-design.md): a whole album or nothing, whatever happens on the way. */
@OptIn(ExperimentalCoroutinesApi::class)
class StudioSaverTest {
    private val smile = PrintedMemory(Memory("First smile", LocalDate.of(2026, 12, 9), YOU, id = "smile"), emptyList())

    private inner class Order(
        private val without: Int = 0,
        private val fail: Throwable? = null,
        private val memory: PrintedMemory = smile,
        private val overOld: Boolean = false,
        private val cleaning: Deferred<Unit> = CompletableDeferred(Unit),
    ) : StudioOrder {
        override var kind = PrintKind.MEMORIES
        override var smallWillDo = false
        val photos = CompletableDeferred<Unit>()
        val drawn = CompletableDeferred<Unit>()
        var prepared = 0
        var made = emptyList<PrintedMemory>()
        var discarded = 0
        var closed = 0

        override suspend fun prepare(): ReadyToPrint {
            prepared++
            photos.await()
            return ReadyToPrint(listOf(memory), without)
        }

        override suspend fun make(
            memories: List<PrintedMemory>,
            onPage: (Int, Int) -> Unit,
        ): Int {
            onPage(1, 2)
            drawn.await()
            fail?.let { throw it }
            made = memories
            return 2
        }

        override suspend fun discard(): Boolean {
            cleaning.await()
            discarded++
            return !overOld
        }

        override fun close() {
            closed++
        }
    }

    private fun StudioSaver.start(order: Order) {
        choose()
        save(order)
    }

    private fun TestScope.after(step: () -> Unit) {
        step()
        runCurrent()
    }

    @Test
    fun `it gets the photos, makes the pages and says how many`() =
        runTest {
            val saver = StudioSaver(backgroundScope)
            val order = Order()
            assertEquals(StudioState.Ready(), saver.state.value)

            after { saver.start(order) }
            assertEquals(StudioState.GettingPhotos, saver.state.value)
            after { order.photos.complete(Unit) }
            assertEquals(StudioState.Making(1, 2), saver.state.value)
            after { order.drawn.complete(Unit) }
            assertEquals(StudioState.Done(2), saver.state.value)
            assertEquals(listOf(smile), order.made)
            assertEquals(0, order.discarded)
            assertEquals(1, order.closed)

            saver.leave()
            assertEquals(StudioState.Ready(), saver.state.value)
        }

    @Test
    fun `leaving the screen while pages are made does not stop it, and a second one waits its turn`() =
        runTest {
            val saver = StudioSaver(backgroundScope)
            val order = Order()
            val second = Order()
            after { saver.start(order) }
            after { order.photos.complete(Unit) }
            after { saver.leave() }
            after { saver.start(second) }
            assertEquals(StudioState.Making(1, 2), saver.state.value)
            assertEquals(0, second.prepared)
        }

    @Test
    fun `leaving the screen before that stops it, as nobody would see a question`() =
        runTest {
            val saver = StudioSaver(backgroundScope)
            val order = Order()
            after { saver.start(order) }
            after { saver.leave() }
            assertEquals(StudioState.Ready(), saver.state.value)
            assertEquals(1, order.discarded)
        }

    @Test
    fun `how it ended while the parent was away shows next time, a failure too`() =
        runTest {
            val saver = StudioSaver(backgroundScope)
            val order = Order(fail = IOException("full"))
            order.photos.complete(Unit)
            assertNull(saver.unseen)
            after { saver.start(order) }
            after { saver.leave() }
            assertEquals(PrintKind.MEMORIES, saver.unseen)
            after { order.drawn.complete(Unit) }
            assertEquals(StudioState.Ready(StudioProblem.NOT_SAVED), saver.state.value)
            assertEquals(PrintKind.MEMORIES, saver.unseen)

            saver.interrupt()
            assertEquals(PrintKind.MEMORIES, saver.unseen, "a tapped reminder does not hide it")
            saver.leave()
            assertNull(saver.unseen)
        }

    @Test
    fun `a tapped reminder over the question stops it, but not pages being made`() =
        runTest {
            val saver = StudioSaver(backgroundScope)
            val asking = Order(without = 1)
            asking.photos.complete(Unit)
            after { saver.start(asking) }
            after { saver.interrupt() }
            assertEquals(StudioState.Ready(), saver.state.value)
            assertEquals(1, asking.discarded)

            val making = Order()
            making.photos.complete(Unit)
            after { saver.start(making) }
            after { saver.interrupt() }
            assertEquals(StudioState.Making(1, 2), saver.state.value)
        }

    @Test
    fun `a new one waits until a cancelled one has cleaned up`() =
        runTest {
            val saver = StudioSaver(backgroundScope)
            val cleaning = CompletableDeferred<Unit>()
            val order = Order(cleaning = cleaning)
            val second = Order()
            after { saver.start(order) }
            after { saver.cancel() }
            after { saver.start(second) }
            assertEquals(0, second.prepared)

            after { cleaning.complete(Unit) }
            assertEquals(StudioState.Ready(), saver.state.value)
            after { saver.start(second) }
            assertEquals(1, second.prepared)
        }

    @Test
    fun `a place picked before the app was closed is cleared, and the parent asked again`() =
        runTest {
            val saver = StudioSaver(backgroundScope)
            val order = Order()
            after { saver.save(order) }
            assertEquals(StudioState.Ready(StudioProblem.NOT_SAVED), saver.state.value)
            assertEquals(listOf(0, 1, 1), listOf(order.prepared, order.discarded, order.closed))
        }

    @Test
    fun `it says when an older file was written over`() =
        runTest {
            val saver = StudioSaver(backgroundScope)
            val order = Order(overOld = true)
            order.photos.complete(Unit)
            after { saver.start(order) }
            after { saver.cancel() }
            assertEquals(StudioState.Ready(StudioProblem.OLD_FILE_DAMAGED), saver.state.value)
        }

    @Test
    fun `it asks when a photo is here only as a small copy`() =
        runTest {
            val copies = listOf(PhotoSize.SMALL, PhotoSize.FULL).map { PrintedPhoto(Photo("$it", "smile"), it, 1f) }
            val saver = StudioSaver(backgroundScope)
            val order = Order(memory = PrintedMemory(smile.memory, copies))
            order.photos.complete(Unit)
            after { saver.start(order) }
            assertEquals(StudioState.Asking(without = 0, small = 1), saver.state.value)
        }

    @Test
    fun `it does not ask about a small copy that prints small enough`() =
        runTest {
            val copy = PrintedPhoto(Photo("p", "smile"), PhotoSize.SMALL, 1f)
            val saver = StudioSaver(backgroundScope)
            val order = Order(memory = PrintedMemory(smile.memory, listOf(copy))).apply { smallWillDo = true }
            order.photos.complete(Unit)
            after { saver.start(order) }
            assertEquals(StudioState.Making(1, 2), saver.state.value)

            val missing = Order(without = 1).apply { smallWillDo = true }
            missing.photos.complete(Unit)
            after { order.drawn.complete(Unit) }
            after { saver.start(missing) }
            assertEquals(StudioState.Asking(without = 1, small = 0), saver.state.value)
        }

    @Test
    fun `it knows what it is making until the parent has seen the end`() =
        runTest {
            val saver = StudioSaver(backgroundScope)
            assertNull(saver.unseen)
            val order = Order().apply { kind = PrintKind.FIRST_YEAR }
            order.photos.complete(Unit)
            after { saver.start(order) }
            assertEquals(PrintKind.FIRST_YEAR, saver.unseen)
            after { order.drawn.complete(Unit) }
            assertEquals(PrintKind.FIRST_YEAR, saver.unseen)
            after { saver.leave() }
            assertNull(saver.unseen)

            val album = Order().apply { photos.complete(Unit) }
            after { saver.start(album) }
            assertEquals(PrintKind.MEMORIES, saver.unseen)
        }

    @Test
    fun `it asks before going on without photos, and no means nothing is left behind`() =
        runTest {
            val saver = StudioSaver(backgroundScope)
            val yes = Order(without = 3).apply { drawn.complete(Unit) }
            after { saver.start(yes) }
            after { yes.photos.complete(Unit) }
            assertEquals(StudioState.Asking(without = 3, small = 0), saver.state.value)
            after { saver.answer(true) }
            assertEquals(StudioState.Done(2), saver.state.value)

            val no = Order(without = 1)
            after { saver.start(no) }
            after { no.photos.complete(Unit) }
            after { saver.answer(false) }
            assertEquals(StudioState.Ready(), saver.state.value)
            assertEquals(emptyList<PrintedMemory>(), no.made)
            assertEquals(1, no.discarded)
        }

    @Test
    fun `a full place or a phone short of memory is said, and what was made is removed`() =
        runTest {
            listOf(IOException("full"), OutOfMemoryError()).forEach { trouble ->
                val saver = StudioSaver(backgroundScope)
                val order = Order(fail = trouble)
                order.photos.complete(Unit)
                order.drawn.complete(Unit)
                after { saver.start(order) }
                assertEquals(StudioState.Ready(StudioProblem.NOT_SAVED), saver.state.value)
                assertEquals(1, order.discarded)
            }
        }

    @Test
    fun `cancelling, and signing out, stop it and remove what was made`() =
        runTest {
            listOf(StudioSaver::cancel, StudioSaver::forget).forEach { stop ->
                val saver = StudioSaver(backgroundScope)
                val order = Order()
                saver.start(order)
                stop(saver)
                runCurrent()
                assertEquals(StudioState.Ready(), saver.state.value)
                assertEquals(1, order.discarded)
                assertEquals(emptyList<PrintedMemory>(), order.made)
            }
        }

    @Test
    fun `signing out clears the last result`() =
        runTest {
            val saver = StudioSaver(backgroundScope)
            val order = Order()
            order.photos.complete(Unit)
            order.drawn.complete(Unit)
            after { saver.start(order) }
            assertEquals(StudioState.Done(2), saver.state.value)
            saver.forget()
            assertEquals(StudioState.Ready(), saver.state.value)
        }
}
