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
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class DatabaseEntryStoreTest {
    private val nicosia = ZoneId.of("Asia/Nicosia")
    private val at = LocalDateTime.of(2026, 12, 18, 14, 0)
    private val halfPastTwelve = Instant.parse("2026-12-18T12:30:00Z")

    private class Context(
        override val authorId: String,
    ) : LogContext {
        override val familyId = "family-1"
        override val childId = "child-1"

        override fun nameOf(userId: String) = if (userId == "user-sam") "Sam" else "Someone"
    }

    private val me = Context("user-me")

    private fun CoroutineScope.store(
        table: EntryTable,
        context: Flow<LogContext?>,
    ) = DatabaseEntryStore(table, context, this, now = { halfPastTwelve }, zone = { nicosia })

    /** Stands in for the phone's database table: rows by family, recording each write. */
    private class FakeEntryTable : EntryTable {
        val stored = MutableStateFlow(emptyList<EntryRow>())
        val writes = mutableListOf<String>()

        override fun rows(familyId: String): Flow<List<EntryRow>> {
            val ofFamily = { rows: List<EntryRow> -> rows.filter { it.familyId == familyId } }
            return stored.map(ofFamily)
        }

        override suspend fun insert(row: EntryRow) {
            writes += "insert ${row.id}"
            stored.value += row
        }

        override suspend fun update(row: EntryRow) {
            writes += "update ${row.id}"
            stored.value =
                stored.value.map { old ->
                    if (old.id != row.id) {
                        old
                    } else {
                        old.copy(
                            type = row.type,
                            occurredAt = row.occurredAt,
                            timeZone = row.timeZone,
                            details = row.details,
                            updatedBy = row.updatedBy,
                            updatedAt = row.updatedAt,
                        )
                    }
                }
        }

        override suspend fun delete(id: String) {
            writes += "delete $id"
            stored.value = stored.value.filterNot { it.id == id }
        }
    }

    @Test
    fun `an added entry appears in the book`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val bottle = Entry.Bottle(at, YOU, 120, Milk.FORMULA)
            store.add(bottle)
            assertEquals(listOf(bottle), store.book.value.entries)
            assertEquals(
                "family-1",
                table.stored.value
                    .single()
                    .familyId,
            )
        }

    @Test
    fun `an edit keeps family child and author`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            val samsDose =
                EntryRow(
                    "e1",
                    "family-1",
                    "child-1",
                    "medicine",
                    "2026-12-18T12:00:00Z",
                    "Asia/Nicosia",
                    """{"name":"Calpol","amount":"2.5","unit":"ml"}""",
                    "user-sam",
                    null,
                    "2026-12-18T12:00:01Z",
                    "2026-12-18T12:00:01Z",
                )
            table.stored.value = listOf(samsDose)
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val dose = store.book.value.find("e1") as Entry.Medicine
            store.update(dose.copy(amount = "5"), by = YOU)
            val saved = table.stored.value.single()
            assertEquals(listOf("update e1"), table.writes)
            assertEquals("user-sam", saved.authorId)
            assertEquals("family-1", saved.familyId)
            assertEquals("child-1", saved.childId)
            val shown = store.book.value.find("e1") as Entry.Medicine
            assertEquals("5", shown.amount)
            assertEquals("Sam", shown.by)
            assertEquals(YOU, shown.changedBy)
        }

    @Test
    fun `a delete removes it`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val vaccine = Entry.Vaccine(at, YOU, "MMR")
            store.add(vaccine)
            store.delete(vaccine.id)
            assertEquals(emptyList<Entry>(), store.book.value.entries)
            assertEquals(listOf("insert ${vaccine.id}", "delete ${vaccine.id}"), table.writes)
        }

    @Test
    fun `the book is newest first`() =
        runTest(UnconfinedTestDispatcher()) {
            val store = backgroundScope.store(FakeEntryTable(), MutableStateFlow(me))
            val early = Entry.Vaccine(at, YOU, "MMR")
            val late = Entry.Vaccine(at.plusHours(1), YOU, "6-in-1")
            store.add(early)
            store.add(late)
            assertEquals(listOf(late, early), store.book.value.entries)
        }

    @Test
    fun `signing out empties the book`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            val context = MutableStateFlow<LogContext?>(me)
            val store = backgroundScope.store(table, context)
            store.add(Entry.Vaccine(at, YOU, "MMR"))
            context.value = null
            assertEquals(emptyList<Entry>(), store.book.value.entries)
            store.add(Entry.Vaccine(at, YOU, "BCG"))
            assertEquals(1, table.writes.size)
        }

    @Test
    fun `another family's entries are not shown`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            table.stored.value =
                listOf(
                    EntryRow("x", "family-2", "child-2", "vaccine", NOON, "UTC", """{"name":"MMR"}""", "user-x"),
                )
            val store = backgroundScope.store(table, MutableStateFlow(me))
            assertNull(store.book.value.find("x"))
        }

    @Test
    fun `entries from the other parent show their name`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            val samsPhone = backgroundScope.store(table, MutableStateFlow(Context("user-sam")))
            val myPhone = backgroundScope.store(table, MutableStateFlow(me))
            val nappy = Entry.Nappy(at, YOU, NappyKind.WET, rash = false)
            samsPhone.add(nappy)
            assertEquals(
                "Sam",
                myPhone.book.value
                    .find(nappy.id)!!
                    .by,
            )
        }

    private companion object {
        const val NOON = "2026-12-18T12:00:00Z"
    }
}
