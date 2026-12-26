package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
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

    /** Stands in for the phone's database table: rows by family and child, recording each write. */
    private open class FakeEntryTable : EntryTable {
        val stored = MutableStateFlow(emptyList<EntryRow>())
        val writes = mutableListOf<String>()
        val edits = mutableListOf<EntryEdit>()

        override fun rows(
            familyId: String,
            childId: String,
        ): Flow<List<EntryRow>> {
            val ofChild = { rows: List<EntryRow> -> rows.filter { it.familyId == familyId && it.childId == childId } }
            return stored.map(ofChild)
        }

        override suspend fun insert(row: EntryRow) {
            writes += "insert ${row.id}"
            stored.value += row
        }

        override suspend fun update(
            id: String,
            edit: (EntryRow) -> EntryEdit,
        ) {
            writes += "update $id"
            stored.value.find { it.id == id }?.let { save(edit(it)) }
        }

        private fun save(edit: EntryEdit) {
            edits += edit
            stored.value =
                stored.value.map { old ->
                    if (old.id != edit.id) {
                        old
                    } else {
                        old.copy(
                            type = edit.type,
                            occurredAt = edit.occurredAt ?: old.occurredAt,
                            timeZone = edit.timeZone ?: old.timeZone,
                            details = edit.details ?: old.details,
                            endedAt = edit.endedAt ?: old.endedAt,
                            updatedBy = edit.updatedBy,
                            updatedAt = edit.updatedAt,
                        )
                    }
                }
        }

        override suspend fun switch(
            id: String,
            edit: (EntryRow) -> EntryEdit?,
            next: EntryRow,
        ) {
            val change = stored.value.find { it.id == id }?.let(edit) ?: return
            save(change)
            stored.value += next
            writes += "switch $id to ${next.id}"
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

    @Test
    fun `another child's entries are not shown`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            table.stored.value =
                listOf(
                    EntryRow("y", "family-1", "child-2", "vaccine", NOON, "UTC", """{"name":"MMR"}""", "user-me"),
                )
            val store = backgroundScope.store(table, MutableStateFlow(me))
            assertNull(store.book.value.find("y"))
        }

    @Test
    fun `writes are saved in the order they were made`() =
        runTest(UnconfinedTestDispatcher()) {
            val firstWriteHeld = CompletableDeferred<Unit>()
            val table =
                object : FakeEntryTable() {
                    override suspend fun insert(row: EntryRow) {
                        if (writes.isEmpty()) firstWriteHeld.await()
                        super.insert(row)
                    }
                }
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val vaccine = Entry.Vaccine(at, YOU, "MMR")
            store.add(vaccine)
            store.delete(vaccine.id)
            firstWriteHeld.complete(Unit)
            assertEquals(listOf("insert ${vaccine.id}", "delete ${vaccine.id}"), table.writes)
            assertEquals(emptyList<Entry>(), store.book.value.entries)
        }

    @Test
    fun `changing only the dose keeps the stored time and details sent are the new ones`() =
        runTest(UnconfinedTestDispatcher()) {
            // 01:30 GMT on 25 October 2026 is the second 01:30 in London that night (clocks went back at 02:00 BST).
            // Turning the shown 01:30 back into a moment would pick the first one, an hour earlier.
            val table = FakeEntryTable()
            table.stored.value =
                listOf(
                    EntryRow(
                        "e1",
                        "family-1",
                        "child-1",
                        "medicine",
                        "2026-10-25T01:30:00Z",
                        "Europe/London",
                        """{"name":"Calpol","amount":"2.5","unit":"ml"}""",
                        "user-me",
                    ),
                )
            val london = ZoneId.of("Europe/London")
            val store = DatabaseEntryStore(table, MutableStateFlow(me), backgroundScope, zone = { london })
            val dose = store.book.value.find("e1") as Entry.Medicine
            store.update(dose.copy(amount = "5"), by = YOU)
            val edit = table.edits.single()
            assertNull(edit.occurredAt)
            assertNull(edit.timeZone)
            assertEquals(
                Json.parseToJsonElement("""{"name":"Calpol","amount":"5","unit":"ml"}"""),
                Json.parseToJsonElement(edit.details!!),
            )
            assertEquals(
                "2026-10-25T01:30:00Z",
                table.stored.value
                    .single()
                    .occurredAt,
            )
        }

    // Issue 189. In Cyprus the clocks go from 04:00 back to 03:00 on 25 October 2026, at 01:00 UTC.
    @Test
    fun `C3 what is logged in the hour that comes twice is kept in the one it was logged in, and in order`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            var now = Instant.parse("2026-10-25T00:30:00Z")
            val store = DatabaseEntryStore(table, MutableStateFlow(me), backgroundScope, { now }, { nicosia })
            val halfPastThree = LocalDateTime.of(2026, 10, 25, 3, 30)
            val first = Entry.Medicine(halfPastThree, YOU, "Calpol", "2.5", DoseUnit.ML)
            store.add(first)
            now = Instant.parse("2026-10-25T01:10:00Z")
            val second = Entry.Medicine(halfPastThree.minusMinutes(20), YOU, "Calpol", "2.5", DoseUnit.ML)
            store.add(second)

            assertEquals(
                listOf("2026-10-25T00:30:00Z", "2026-10-25T01:10:00Z"),
                table.stored.value.map { it.occurredAt },
            )
            assertEquals(listOf(second, first), store.book.value.entries)
            assertEquals(now, store.book.value.momentOf(second))
            val medicines = store.book.value.only(Category.HEALTH)
            assertEquals(listOf(second, first), medicines.entries)
        }

    @Test
    fun `a side switched in the second of the two hours ends and follows in it`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            val now = Instant.parse("2026-10-25T01:10:00Z")
            val store = DatabaseEntryStore(table, MutableStateFlow(me), backgroundScope, { now }, { nicosia })
            val tenPast = LocalDateTime.of(2026, 10, 25, 3, 10)
            val left = Entry.Breastfeed(tenPast.minusHours(1), YOU, Side.LEFT, null)
            store.add(left)
            val right = Entry.Breastfeed(tenPast, YOU, Side.RIGHT, null)
            store.switchSide(left.copy(minutes = 120, ended = tenPast), by = YOU, original = left, next = right)
            assertEquals(
                listOf("2026-10-24T23:10:00Z" to now.toString(), now.toString() to null),
                table.stored.value.map { it.occurredAt to it.endedAt },
            )
        }

    // The server refuses an end before the start, and the edit would be dropped.
    @Test
    fun `C4 an edited side never ends before it begins, in the hour that comes twice`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            var now = Instant.parse("2026-10-25T01:25:00Z")
            val store = DatabaseEntryStore(table, MutableStateFlow(me), backgroundScope, { now }, { nicosia })
            val three = LocalDateTime.of(2026, 10, 25, 3, 0)
            val row = { table.stored.value.single() }
            val times = { row().occurredAt to row().endedAt }
            val running = Entry.Breastfeed(three.plusMinutes(20), YOU, Side.LEFT, null)
            store.add(running)

            // At 03:25 the second time, a side begun at 03:20 is given 20 minutes: the second 03:40 is still to come.
            val given = running.copy(minutes = 20, ended = three.plusMinutes(40))
            store.update(given, by = YOU, original = running)
            assertEquals("2026-10-25T01:20:00Z" to "2026-10-25T01:40:00Z", times())

            // One of the first hour, begun later when looked at the next day, with the same end.
            table.stored.value = listOf(row().copy(occurredAt = FIRST_20, endedAt = FIRST_40))
            now = Instant.parse("2026-10-26T12:00:00Z")
            store.update(given.copy(at = three.plusMinutes(30), minutes = 10), by = YOU, original = given)
            assertEquals("2026-10-25T01:30:00Z" to "2026-10-25T01:40:00Z", times())
        }

    // 10 minutes and 70 minutes after 03:20 the clock says 03:30, as it goes back an hour in between.
    @Test
    fun `C4 a side made an hour longer over the clock change ends an hour later`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            val now = Instant.parse("2026-10-26T12:00:00Z")
            val store = DatabaseEntryStore(table, MutableStateFlow(me), backgroundScope, { now }, { nicosia })
            val began = LocalDateTime.of(2026, 10, 25, 3, 20)
            val feed = Entry.Breastfeed(began, YOU, Side.LEFT, 10, ended = began.plusMinutes(10))
            table.stored.value = listOf(feed.toRow(me, nicosia).copy(occurredAt = FIRST_20, endedAt = FIRST_30))
            val row = { table.stored.value.single() }

            store.update(feed.copy(minutes = 70), by = YOU, original = feed)
            assertEquals(FIRST_20 to "2026-10-25T01:30:00Z", row().occurredAt to row().endedAt)

            store.update(feed, by = YOU, original = feed.copy(minutes = 70))
            assertEquals(FIRST_20 to FIRST_30, row().occurredAt to row().endedAt)
        }

    @Test
    fun `changing only the time does not resend the details`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val vaccine = Entry.Vaccine(at, YOU, "MMR")
            store.add(vaccine)
            store.update(vaccine.copy(at = at.plusMinutes(5)), by = YOU)
            val edit = table.edits.single()
            assertNull(edit.details)
            assertEquals("2026-12-18T12:05:00Z", edit.occurredAt)
            assertEquals("Asia/Nicosia", edit.timeZone)
        }

    @Test
    fun `stopping a timed feed sends its end and minutes but not its unchanged time`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val open = Entry.Breastfeed(at, YOU, Side.LEFT, null)
            store.add(open)
            assertNull(
                table.stored.value
                    .single()
                    .endedAt,
            )
            store.update(open.copy(minutes = 13, ended = at.plusSeconds(754)), by = YOU, original = open)
            val edit = table.edits.single()
            assertNull(edit.occurredAt)
            assertEquals("2026-12-18T12:12:34Z", edit.endedAt)
            val details = Json.parseToJsonElement(edit.details!!)
            assertEquals(Json.parseToJsonElement("""{"side":"left","minutes":13}"""), details)
            val shown = store.book.value.find(open.id) as Entry.Breastfeed
            assertEquals(at.plusSeconds(754), shown.ended)
        }

    @Test
    fun `an edit that leaves the end alone does not resend it`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val stopped = Entry.Breastfeed(at, YOU, Side.LEFT, 13, ended = at.plusSeconds(754))
            store.add(stopped)
            store.update(stopped.copy(side = Side.RIGHT), by = YOU, original = stopped)
            assertNull(table.edits.single().endedAt)
        }

    @Test
    fun `a change still waiting when the parent signs out is not saved`() =
        runTest(UnconfinedTestDispatcher()) {
            val firstWriteHeld = CompletableDeferred<Unit>()
            val table =
                object : FakeEntryTable() {
                    override suspend fun insert(row: EntryRow) {
                        if (writes.isEmpty()) firstWriteHeld.await()
                        super.insert(row)
                    }
                }
            val signedIn = MutableStateFlow<LogContext?>(me)
            val store = backgroundScope.store(table, signedIn)
            store.add(Entry.Vaccine(at, YOU, "MMR"))
            val waiting = Entry.Vaccine(at, YOU, "BCG")
            store.add(waiting)
            signedIn.value = null
            firstWriteHeld.complete(Unit)
            assertNull(table.stored.value.find { it.id == waiting.id })
        }

    @Test
    fun `a time-only edit keeps the other parent's dose correction made while the form was open`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            table.stored.value =
                listOf(
                    EntryRow(
                        "e1",
                        "family-1",
                        "child-1",
                        "medicine",
                        NOON,
                        "Asia/Nicosia",
                        """{"name":"Calpol","amount":"2.5","unit":"ml"}""",
                        "user-me",
                    ),
                )
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val opened = store.book.value.find("e1") as Entry.Medicine
            // The other parent corrects the dose while this parent's form is open.
            table.stored.value =
                table.stored.value.map { it.copy(details = """{"name":"Calpol","amount":"5","unit":"ml"}""") }
            store.update(opened.copy(at = opened.at.plusMinutes(5)), by = YOU, original = opened)
            assertNull(table.edits.single().details)
            assertEquals(
                """{"name":"Calpol","amount":"5","unit":"ml"}""",
                table.stored.value
                    .single()
                    .details,
            )
        }

    // Issue 185: the form saves the fields it changed, not the ones it only showed.
    @Test
    fun `C4 a name edit keeps the other parent's dose correction made while the form was open`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val opened = Entry.Medicine(at, YOU, "Calpol", "5", DoseUnit.ML)
            store.add(opened)
            table.stored.value =
                table.stored.value.map { it.copy(details = """{"name":"Calpol","amount":"2","unit":"ml"}""") }
            store.update(opened.copy(name = "Calpol Infant"), by = YOU, original = opened)
            val dose = store.book.value.find(opened.id) as Entry.Medicine
            assertEquals(listOf("Calpol Infant", "2", DoseUnit.ML), listOf(dose.name, dose.amount, dose.unit))
        }

    // The correction may reach the phone after the save was tapped but before it is written.
    @Test
    fun `C4 an edit saved late is merged with the entry as it is by then`() =
        runTest(UnconfinedTestDispatcher()) {
            var full = false
            val table =
                object : FakeEntryTable() {
                    override suspend fun update(
                        id: String,
                        edit: (EntryRow) -> EntryEdit,
                    ) {
                        if (full) error("disk full")
                        super.update(id, edit)
                    }
                }
            val saves = PhoneSaves()
            val store = (backgroundScope + saves).store(table, MutableStateFlow(me))
            val opened = Entry.Medicine(at, YOU, "Calpol", "5", DoseUnit.ML)
            store.add(opened)
            full = true
            store.update(opened.copy(name = "Calpol Infant"), by = YOU, original = opened)
            table.stored.value =
                table.stored.value.map { it.copy(details = """{"name":"Calpol","amount":"2","unit":"ml"}""") }
            full = false
            saves.retry()
            val dose = store.book.value.find(opened.id) as Entry.Medicine
            assertEquals(listOf("Calpol Infant", "2"), listOf(dose.name, dose.amount))
        }

    @Test
    fun `a change made before the store has run is saved when the signed-in family is already known`() =
        runTest {
            val table = FakeEntryTable()
            // A standard test dispatcher runs nothing until the test yields, like a busy main thread.
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val vaccine = Entry.Vaccine(at, YOU, "MMR")
            store.add(vaccine)
            runCurrent()
            assertEquals(listOf("insert ${vaccine.id}"), table.writes)
        }

    @Test
    fun `a failed write does not stop later ones`() =
        runTest(UnconfinedTestDispatcher()) {
            val table =
                object : FakeEntryTable() {
                    override suspend fun insert(row: EntryRow) {
                        if ("MMR" in row.details) error("disk full")
                        super.insert(row)
                    }
                }
            val store = backgroundScope.store(table, MutableStateFlow(me))
            store.add(Entry.Vaccine(at, YOU, "MMR"))
            val second = Entry.Vaccine(at, YOU, "BCG")
            store.add(second)
            assertEquals(listOf(second), store.book.value.entries)
        }

    // Issue 136: the entry comes back as it was logged, once, however late it is saved.
    @Test
    fun `an entry the phone could not save is saved later with its own time and id`() =
        runTest(UnconfinedTestDispatcher()) {
            var full = true
            var zone = nicosia
            val table =
                object : FakeEntryTable() {
                    override suspend fun insert(row: EntryRow) {
                        if (full) error("disk full")
                        super.insert(row)
                    }
                }
            val saves = PhoneSaves()
            val scope = backgroundScope + saves
            val store = DatabaseEntryStore(table, MutableStateFlow(me), scope, { halfPastTwelve }, { zone })
            val dose = Entry.Medicine(at, YOU, "Calpol", "2.5", DoseUnit.ML)
            store.add(dose)
            assertEquals(1, saves.unsaved.value.count)

            full = false
            zone = ZoneId.of("Europe/London")
            saves.retry()
            val row = table.stored.value.single()
            // 14:00 in Nicosia in December is 12:00 UTC, wherever the phone is by the time it is saved.
            assertEquals(listOf(dose.id, NOON, "Asia/Nicosia"), listOf(row.id, row.occurredAt, row.timeZone))
        }

    // Issue 142: closing the app or a full phone between the two would leave two sides running, or none.
    @Test
    fun `switching side ends one side and starts the other in one save`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val left = Entry.Breastfeed(at, YOU, Side.LEFT, null)
            store.add(left)
            val ended = left.copy(minutes = 10, ended = at.plusMinutes(10))
            val right = Entry.Breastfeed(at.plusMinutes(10), YOU, Side.RIGHT, null)
            store.switchSide(ended, by = YOU, original = left, next = right)
            assertEquals(listOf("insert ${left.id}", "switch ${left.id} to ${right.id}"), table.writes)
            assertEquals(
                listOf(right.id),
                store.book.value
                    .openFeeds()
                    .map { it.id },
            )
            val saved = store.book.value.find(left.id) as Entry.Breastfeed
            assertEquals(10, saved.minutes)
            assertEquals(at.plusMinutes(10), saved.ended)
        }

    // Issue 188: the other parent's change reached this phone just before the tap; the switch left a side running.
    @Test
    fun `C4 switching a side that has just ended or been deleted starts nothing`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            val store = backgroundScope.store(table, MutableStateFlow(me))
            val left = Entry.Breastfeed(at, YOU, Side.LEFT, null)
            val right = Entry.Breastfeed(at.plusMinutes(10), YOU, Side.RIGHT, null)
            val byThem = left.copy(minutes = 5, ended = at.plusMinutes(5))
            val switch = {
                val ended = left.copy(minutes = 10, ended = at.plusMinutes(10))
                store.switchSide(ended, YOU, original = left, next = right)
            }
            store.add(left)
            store.update(byThem, by = YOU, original = left)
            switch()
            val kept = store.book.value.entries
            assertEquals(listOf(byThem), kept.map { it.withoutChange() })

            store.delete(left.id)
            switch()
            assertEquals(emptyList<Entry>(), store.book.value.entries)
        }

    private fun Entry.withoutChange() = (this as Entry.Breastfeed).copy(changedBy = null)

    // Issue 136: a corrected time, too, is the one on the clock it was corrected on.
    @Test
    fun `an edit the phone could not save is saved later on the clock it was made on`() =
        runTest(UnconfinedTestDispatcher()) {
            var full = false
            var zone = nicosia
            val table =
                object : FakeEntryTable() {
                    override suspend fun update(
                        id: String,
                        edit: (EntryRow) -> EntryEdit,
                    ) {
                        if (full) error("disk full")
                        super.update(id, edit)
                    }
                }
            val saves = PhoneSaves()
            val scope = backgroundScope + saves
            val store = DatabaseEntryStore(table, MutableStateFlow(me), scope, { halfPastTwelve }, { zone })
            val dose = Entry.Medicine(at.minusHours(1), YOU, "Calpol", "2.5", DoseUnit.ML)
            store.add(dose)

            full = true
            store.update(dose.copy(at = at), YOU, dose)
            full = false
            zone = ZoneId.of("Europe/London")
            saves.retry()
            val row = table.stored.value.single()
            assertEquals(listOf(NOON, "Asia/Nicosia"), listOf(row.occurredAt, row.timeZone))
        }

    private companion object {
        const val NOON = "2026-12-18T12:00:00Z"

        /** 03:20, 03:30 and 03:40 in Cyprus the first time on 25 October 2026, before the clocks go back. */
        const val FIRST_20 = "2026-10-25T00:20:00Z"
        const val FIRST_30 = "2026-10-25T00:30:00Z"
        const val FIRST_40 = "2026-10-25T00:40:00Z"
    }

    @Test
    fun `a time zone change shows the entries on the new clock`() =
        runTest(UnconfinedTestDispatcher()) {
            // A bottle at 14:00 in Nicosia (UTC+2 in winter) is at 12:00 in London (UTC+0).
            val table = FakeEntryTable()
            var zone = nicosia
            val zoneChanges = MutableSharedFlow<Unit>()
            val signedIn = MutableStateFlow(me)
            val store = DatabaseEntryStore(table, signedIn, backgroundScope, zone = { zone }, zoneChanges = zoneChanges)
            store.add(Entry.Bottle(at, YOU, 120, Milk.FORMULA))
            zone = ZoneId.of("Europe/London")
            zoneChanges.emit(Unit)
            assertEquals(
                LocalDateTime.of(2026, 12, 18, 12, 0),
                store.book.value.entries
                    .single()
                    .at,
            )
        }

    @Test
    fun `an edit keeps what an import read but the form does not show`() =
        runTest(UnconfinedTestDispatcher()) {
            val table = FakeEntryTable()
            val vaccine = Entry.Vaccine(at, YOU, "MMR")
            val kept = """{"name":"MMR","imported":{"note":"Left leg"}}"""
            table.insert(vaccine.toRow(me, nicosia).copy(details = kept, importId = "import-1"))
            val store = backgroundScope.store(table, MutableStateFlow(me))
            store.update(
                store.book.value.entries
                    .filterIsInstance<Entry.Vaccine>()
                    .single()
                    .copy(name = "MMR 1"),
                by = YOU,
            )
            assertEquals(
                Json.parseToJsonElement("""{"name":"MMR 1","imported":{"note":"Left leg"}}"""),
                Json.parseToJsonElement(
                    table.stored.value
                        .single()
                        .details,
                ),
            )
        }
}
