package com.alezenonos.nestbaby.exporting

import com.alezenonos.nestbaby.logbook.EntryEdit
import com.alezenonos.nestbaby.logbook.EntryRow
import com.alezenonos.nestbaby.logbook.EntryTable
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.MemoryEdit
import com.alezenonos.nestbaby.logbook.MemoryRow
import com.alezenonos.nestbaby.logbook.MemoryTable
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.io.IOException
import java.time.LocalDate

/** Saving a copy from the parent's tap to the file: done, failed, and signed out meanwhile. */
@OptIn(ExperimentalCoroutinesApi::class)
class CopyFlowTest {
    private data class Context(
        override val authorId: String = "user-me",
        override val familyId: String = "family-1",
        override val childId: String = "child-1",
    ) : LogContext {
        override fun nameOf(userId: String) = "Alex"
    }

    private val asked = mutableListOf<Pair<String, String>>()
    private var gate = CompletableDeferred(Unit)

    private val entries =
        object : EntryTable {
            override fun rows(
                familyId: String,
                childId: String,
            ): Flow<List<EntryRow>> =
                flow {
                    asked += familyId to childId
                    gate.await()
                    val at = "2026-12-19T04:40:00Z"
                    val row = EntryRow("e", familyId, childId, "vaccine", at, "UTC", "{}", "user-me")
                    emit(listOf(row, row.copy(id = "e2")))
                }

            override suspend fun insert(row: EntryRow) = Unit

            override suspend fun update(edit: EntryEdit) = Unit

            override suspend fun delete(id: String) = Unit
        }

    private val memories =
        object : MemoryTable {
            override fun rows(
                familyId: String,
                childId: String,
            ): Flow<List<MemoryRow>> =
                flow {
                    asked += familyId to childId
                    emit(listOf(MemoryRow("m", familyId, childId, "First smile", "2026-12-18", null, "user-me")))
                }

            override suspend fun insert(row: MemoryRow) = Unit

            override suspend fun update(edit: MemoryEdit) = Unit

            override suspend fun delete(id: String) = Unit
        }

    /** The file the parent picked; [content] is what was in it before, if anything. */
    private class Place(
        var content: ByteArray? = ByteArray(0),
        private val full: Boolean = false,
    ) : CopyPlace {
        override suspend fun isNew() = content?.isEmpty() == true

        override suspend fun write(bytes: ByteArray) {
            content = if (full) bytes.copyOf(1) else bytes
            if (full) throw IOException("full")
        }

        override suspend fun delete() {
            content = null
        }
    }

    private val context = MutableStateFlow<LogContext?>(Context())
    private val file = Place()
    private val mia = CopiedBaby("Mia", LocalDate.of(2026, 10, 16), sex = null)
    private val done = CopyState.Done(3, LocalDate.of(2026, 12, 19))

    private fun flowTest(body: suspend CoroutineScope.(CopyFlow) -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            val flow = CopyFlow(entries, memories, context, backgroundScope) { LocalDate.of(2026, 12, 19) }
            backgroundScope.body(flow)
        }

    @Test
    fun `a saved copy says how many records are in it and when it was saved`() =
        flowTest { flow ->
            assertEquals(CopyState.Ready(), flow.state.value)
            flow.save(mia, file)
            assertEquals(done, flow.state.value)
            assertEquals(listOf("family-1" to "child-1", "family-1" to "child-1"), asked)
            assertEquals("PK", file.content?.decodeToString(0, 2))
        }

    @Test
    fun `half a new file is taken away again, and trying again works`() =
        flowTest { flow ->
            val full = Place(full = true)
            flow.save(mia, full)
            assertEquals(CopyState.Ready(NOT_COPIED), flow.state.value)
            assertNull(full.content, "a broken file must not pass for a copy")
            flow.save(mia, file)
            assertEquals(done, flow.state.value)
        }

    @Test
    fun `a file that was there before is never deleted, and the parent is told to check it`() =
        flowTest { flow ->
            val older = Place("last month".toByteArray(), full = true)
            flow.save(mia, older)
            assertEquals(CopyState.Ready(NOT_REPLACED), flow.state.value)
            assertEquals(1, older.content?.size)
        }

    @Test
    fun `nothing is written when the parent signs out or changes family meanwhile`() {
        val me = Context()
        listOf(null, me.copy(familyId = "f2"), me.copy(authorId = "u2"), me.copy(childId = "c2")).forEach { other ->
            context.value = me
            gate = CompletableDeferred()
            val new = Place()
            flowTest { flow ->
                flow.save(mia, new)
                assertEquals(CopyState.Saving, flow.state.value)
                context.value = other
                gate.complete(Unit)
                assertEquals(CopyState.Ready(NOT_COPIED), flow.state.value)
                assertNull(new.content, "the empty file the phone made is taken away")
            }
        }
    }

    @Test
    fun `without a family there is nothing to copy, and an older file stays whole`() =
        flowTest { flow ->
            context.value = null
            val older = Place("last month".toByteArray())
            flow.save(mia, older)
            assertEquals(CopyState.Ready(NOT_COPIED), flow.state.value)
            assertEquals("last month", older.content?.decodeToString())
        }

    @Test
    fun `leaving starts afresh, but not while a copy is being saved, so its result is seen`() =
        flowTest { flow ->
            gate = CompletableDeferred()
            flow.save(mia, file)
            flow.leave()
            assertEquals(CopyState.Saving, flow.state.value)
            gate.complete(Unit)
            assertEquals(done, flow.state.value)
            flow.leave()
            assertEquals(CopyState.Ready(), flow.state.value)
        }

    @Test
    fun `signing out leaves nothing behind for the next parent`() =
        flowTest { flow ->
            gate = CompletableDeferred()
            flow.save(mia, file)
            flow.forget()
            assertEquals(CopyState.Ready(), flow.state.value)
            gate.complete(Unit)
            assertEquals(CopyState.Ready(), flow.state.value)
        }
}
