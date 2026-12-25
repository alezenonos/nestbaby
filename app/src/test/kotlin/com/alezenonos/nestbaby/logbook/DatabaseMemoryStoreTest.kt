package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class DatabaseMemoryStoreTest {
    private val today = LocalDate.of(2026, 12, 20)
    private val halfPastTwelve = Instant.parse("2026-12-20T12:30:00Z")

    private class Context(
        override val authorId: String,
        override val familyId: String = "family-1",
        override val childId: String = "child-1",
    ) : LogContext {
        override fun nameOf(userId: String) = if (userId == "user-sam") "Sam" else "Someone"
    }

    private val me = Context("user-me")

    private fun CoroutineScope.store(
        table: MemoryTable,
        context: Flow<LogContext?>,
    ) = DatabaseMemoryStore(table, context, this, now = { halfPastTwelve })

    /** Stands in for the phone's memory table: rows by family and child, recording each write. */
    private open class FakeMemoryTable : MemoryTable {
        val stored = MutableStateFlow(emptyList<MemoryRow>())
        val writes = mutableListOf<String>()
        val edits = mutableListOf<MemoryEdit>()

        override fun rows(
            familyId: String,
            childId: String,
        ): Flow<List<MemoryRow>> {
            val ofChild = { rows: List<MemoryRow> -> rows.filter { it.familyId == familyId && it.childId == childId } }
            return stored.map(ofChild)
        }

        override suspend fun insert(row: MemoryRow) {
            writes += "insert ${row.id}"
            stored.value += row
        }

        override suspend fun update(edit: MemoryEdit) {
            writes += "update ${edit.id}"
            edits += edit
            stored.value =
                stored.value.map { old ->
                    if (old.id != edit.id) {
                        old
                    } else {
                        old.copy(
                            title = edit.title ?: old.title,
                            occurredOn = edit.occurredOn ?: old.occurredOn,
                            note = edit.note ?: old.note,
                            festive = if (edit.festive == null) old.festive else edit.festive.ifEmpty { null },
                            updatedBy = edit.updatedBy,
                            updatedAt = edit.updatedAt,
                        )
                    }
                }
        }

        override suspend fun delete(id: String) {
            writes += "delete $id"
            stored.value = stored.value.filterNot { it.id == id }
        }
    }

    private fun samsRow(
        id: String = "m1",
        note: String? = "At bath time.",
        occurredOn: String = "2026-12-18",
        createdAt: String? = "2026-12-18T19:00:00Z",
        updatedAt: String? = createdAt,
    ) = MemoryRow(
        id = id,
        familyId = "family-1",
        childId = "child-1",
        title = "First smile",
        occurredOn = occurredOn,
        note = note,
        authorId = "user-sam",
        updatedBy = "user-sam",
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    @Test
    fun `an added memory is saved for the family and child and shown`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeMemoryTable()
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val smile = Memory("First smile", today, YOU, "At bath time.")
            store.add(smile)
            val row = table.stored.value.single()
            assertEquals(smile.id, row.id)
            assertEquals("family-1", row.familyId)
            assertEquals("child-1", row.childId)
            assertEquals("user-me", row.authorId)
            assertEquals("2026-12-20", row.occurredOn)
            assertEquals("At bath time.", row.note)
            val shown = store.memories.value.single()
            assertEquals("First smile", shown.title)
            assertEquals(today, shown.date)
            assertEquals(YOU, shown.by)
            assertNull(shown.changedBy)
        }

    @Test
    fun `an added memory is stamped with when it was written so it sorts before the server has seen it`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeMemoryTable()
            val store = backgroundScope.store(table, MutableStateFlow(me))
            store.add(Memory("First smile", today, YOU))
            val row = table.stored.value.single()
            assertEquals("2026-12-20T12:30:00Z", row.createdAt)
            assertEquals("2026-12-20T12:30:00Z", row.updatedAt)
            assertEquals(
                halfPastTwelve,
                store.memories.value
                    .single()
                    .written,
            )
        }

    @Test
    fun `memories are newest date first and on one date the one written last first`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeMemoryTable()
            table.stored.value =
                listOf(
                    samsRow("old", occurredOn = "2026-10-19", createdAt = "2026-10-19T10:00:00Z"),
                    samsRow("morning", occurredOn = "2026-12-18", createdAt = "2026-12-18T08:00:00Z"),
                    samsRow("evening", occurredOn = "2026-12-18", createdAt = "2026-12-18T20:00:00Z"),
                )
            val store = backgroundScope.store(table, MutableStateFlow(me))
            assertEquals(listOf("evening", "morning", "old"), store.memories.value.map { it.id })
        }

    @Test
    fun `the other parent's memory shows their name and an empty note when it has none`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeMemoryTable()
            table.stored.value = listOf(samsRow(note = null))
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val shown = store.memories.value.single()
            assertEquals("Sam", shown.by)
            assertEquals("", shown.note)
            assertEquals(LocalDate.of(2026, 12, 18), shown.date)
            assertNull(shown.changedBy)
        }

    @Test
    fun `a memory changed after it was written shows who changed it`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeMemoryTable()
            table.stored.value = listOf(samsRow(updatedAt = "2026-12-19T09:00:00Z").copy(updatedBy = "user-me"))
            val store = backgroundScope.store(table, MutableStateFlow(me))
            assertEquals(
                YOU,
                store.memories.value
                    .single()
                    .changedBy,
            )
        }

    @Test
    fun `a row whose date cannot be read is left out`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeMemoryTable()
            table.stored.value = listOf(samsRow("bad", occurredOn = "someday"), samsRow("good"))
            val store = backgroundScope.store(table, MutableStateFlow(me))
            assertEquals(listOf("good"), store.memories.value.map { it.id })
        }

    @Test
    fun `an edit sends only the fields that changed and keeps the author`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeMemoryTable()
            table.stored.value = listOf(samsRow())
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val opened = store.memories.value.single()
            store.update(opened.copy(title = "First real smile"), by = YOU, original = opened)
            val edit = table.edits.single()
            assertEquals("First real smile", edit.title)
            assertNull(edit.occurredOn)
            assertNull(edit.note)
            assertEquals("user-me", edit.updatedBy)
            assertEquals("2026-12-20T12:30:00Z", edit.updatedAt)
            val shown = store.memories.value.single()
            assertEquals("First real smile", shown.title)
            assertEquals("Sam", shown.by)
            assertEquals(YOU, shown.changedBy)
            assertEquals(
                "user-sam",
                table.stored.value
                    .single()
                    .authorId,
            )
        }

    @Test
    fun `a date-only edit keeps the other parent's note written while the form was open`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeMemoryTable()
            table.stored.value = listOf(samsRow())
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val opened = store.memories.value.single()
            // The other parent adds to the note while this parent's form is open.
            table.stored.value = table.stored.value.map { it.copy(note = "At bath time, and again at lunch.") }
            store.update(opened.copy(date = LocalDate.of(2026, 12, 17)), by = YOU, original = opened)
            val edit = table.edits.single()
            assertEquals("2026-12-17", edit.occurredOn)
            assertNull(edit.title)
            assertNull(edit.note)
            assertEquals(
                "At bath time, and again at lunch.",
                table.stored.value
                    .single()
                    .note,
            )
        }

    @Test
    fun `clearing the note sends an empty note`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeMemoryTable()
            table.stored.value = listOf(samsRow())
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val opened = store.memories.value.single()
            store.update(opened.copy(note = ""), by = YOU, original = opened)
            assertEquals("", table.edits.single().note)
            assertEquals(
                "",
                store.memories.value
                    .single()
                    .note,
            )
        }

    @Test
    fun `a festive touch is saved with the memory and shown`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeMemoryTable()
            val store = backgroundScope.store(table, MutableStateFlow(me))
            store.add(Memory("The tree is up", today, YOU, festive = Festive.CHRISTMAS))
            store.add(Memory("First smile", today, YOU))
            assertEquals(listOf("christmas", null), table.stored.value.map { it.festive })
            assertEquals(
                setOf(Festive.CHRISTMAS, null),
                store.memories.value
                    .map { it.festive }
                    .toSet(),
            )
        }

    @Test
    fun `changing or taking off a festive touch sends only that`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeMemoryTable()
            table.stored.value = listOf(samsRow())
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val plain = store.memories.value.single()
            store.update(plain.copy(festive = Festive.EASTER), by = YOU, original = plain)
            val touched = store.memories.value.single()
            assertEquals(Festive.EASTER, touched.festive)
            store.update(touched.copy(festive = null), by = YOU, original = touched)
            assertNull(
                store.memories.value
                    .single()
                    .festive,
            )
            store.update(plain.copy(title = "Smile"), by = YOU, original = plain)
            assertEquals(listOf("easter", "", null), table.edits.map { it.festive })
            assertEquals(listOf(null, null, "Smile"), table.edits.map { it.title })
        }

    @Test
    fun `a touch from a newer version of the app is shown as none`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeMemoryTable()
            table.stored.value = listOf(samsRow().copy(festive = "carnival"))
            assertNull(
                backgroundScope
                    .store(table, MutableStateFlow(me))
                    .memories.value
                    .single()
                    .festive,
            )
        }

    @Test
    fun `without the original an edit compares with the memory on show`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeMemoryTable()
            table.stored.value = listOf(samsRow())
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val shown = store.memories.value.single()
            store.update(shown.copy(note = "Twice."), by = YOU)
            val edit = table.edits.single()
            assertEquals("Twice.", edit.note)
            assertNull(edit.title)
            assertNull(edit.occurredOn)
        }

    @Test
    fun `a delete removes it`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeMemoryTable()
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val smile = Memory("First smile", today, YOU)
            store.add(smile)
            store.delete(smile.id)
            assertEquals(emptyList<Memory>(), store.memories.value)
            assertEquals(listOf("insert ${smile.id}", "delete ${smile.id}"), table.writes)
        }

    @Test
    fun `signing out empties the memories and ignores changes`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeMemoryTable()
            val context = MutableStateFlow<LogContext?>(me)
            val store = backgroundScope.store(table, context)
            store.add(Memory("First smile", today, YOU))
            context.value = null
            assertEquals(emptyList<Memory>(), store.memories.value)
            store.add(Memory("Came home", today, YOU))
            assertEquals(1, table.writes.size)
        }

    @Test
    fun `another family's or child's memories are not shown`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeMemoryTable()
            table.stored.value =
                listOf(
                    samsRow("x").copy(familyId = "family-2"),
                    samsRow("y").copy(childId = "child-2"),
                )
            val store = backgroundScope.store(table, MutableStateFlow(me))
            assertEquals(emptyList<Memory>(), store.memories.value)
        }

    @Test
    fun `a memory written on one phone shows on the other with the writer's name`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeMemoryTable()
            val samsPhone = backgroundScope.store(table, MutableStateFlow(Context("user-sam")))
            val myPhone = backgroundScope.store(table, MutableStateFlow(me))
            samsPhone.add(Memory("First smile", today, YOU))
            assertEquals(
                "Sam",
                myPhone.memories.value
                    .single()
                    .by,
            )
        }

    @Test
    fun `a failed write does not stop later ones`() =
        runTest(UnconfinedTestDispatcher()) {
            val table =
                object : FakeMemoryTable() {
                    override suspend fun insert(row: MemoryRow) {
                        if (writes.isEmpty()) {
                            writes += "failed"
                            error("disk full")
                        }
                        super.insert(row)
                    }
                }
            val store = backgroundScope.store(table, MutableStateFlow(me))
            store.add(Memory("First smile", today, YOU))
            store.add(Memory("Came home", today, YOU))
            assertEquals(listOf("Came home"), store.memories.value.map { it.title })
        }
}
