package com.alezenonos.nestbaby.importing

import com.alezenonos.nestbaby.exporting.CopiedBaby
import com.alezenonos.nestbaby.exporting.FamilyCopy
import com.alezenonos.nestbaby.exporting.LogRows
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.EntryRow
import com.alezenonos.nestbaby.logbook.HealthRow
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.MemoryRow
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.toRow
import com.alezenonos.nestbaby.reports.ToldFailures
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import com.alezenonos.nestbaby.logbook.Milk as LoggedMilk

/** Choosing a file, its summary, saving, importing again and undoing. The file's rows are made up. */
@OptIn(ExperimentalCoroutinesApi::class)
class ImportFlowTest {
    @RegisterExtension val told = ToldFailures()

    private data class Context(
        override val authorId: String = "user-me",
        override val familyId: String = "family-1",
        override val childId: String = "child-1",
    ) : LogContext {
        override fun nameOf(userId: String) = "Someone"
    }

    /** Stands in for the phone's database. */
    private class FakeTable : ImportTable {
        val stored = MutableStateFlow(emptyList<ImportBatch>())
        val entries = mutableListOf<EntryRow>()
        val memories = mutableListOf<MemoryRow>()
        val health = mutableListOf<HealthRow>()
        var full = false

        fun rows() = LogRows(entries.toList(), memories.toList(), health.toList())

        /** Holds up looking up the rows here until it is completed. */
        var gate = CompletableDeferred(Unit)

        override fun batches(familyId: String): Flow<List<ImportBatch>> {
            val ofFamily = { all: List<ImportBatch> -> all.filter { it.familyId == familyId } }
            return stored.map(ofFamily)
        }

        override suspend fun known(familyId: String): Map<String, String?> {
            gate.await()
            val undone = stored.value.filter { it.undoneAt != null }.map { it.id }
            val rows =
                entries.map { it.id to it.importId } + memories.map { it.id to it.importId } +
                    health.map { it.id to it.importId }
            return rows.associate { (id, importId) -> id to importId.takeIf { it in undone } }
        }

        override suspend fun logged(
            familyId: String,
            childId: String,
        ): List<EntryRow> {
            val undone = stored.value.filter { it.undoneAt != null }.map { it.id }
            return entries.filter { it.familyId == familyId && it.childId == childId && it.importId !in undone }
        }

        override suspend fun save(changes: ImportChanges) {
            if (full) throw IOException("disk full")
            changes.batch?.let { stored.value += it.copy(records = changes.rows.entries.size) }
            entries += changes.rows.entries
            memories += changes.rows.memories
            health += changes.rows.health
            changes.bringBack.forEach { setUndone(it, null) }
        }

        override suspend fun setUndone(
            importId: String,
            undoneAt: String?,
        ) {
            if (full) throw IOException("disk full")
            stored.value = stored.value.map { if (it.id == importId) it.copy(undoneAt = undoneAt) else it }
        }
    }

    private val table = FakeTable()
    private val context = MutableStateFlow<LogContext?>(Context())
    private var made = 0

    private val now = Instant.parse("2026-12-21T20:00:00Z")

    private fun CoroutineScope.flow() = ImportFlow(table, context, this, { now }, { "import-${++made}" })

    private val header =
        "Type,Start Date/time (Epoch),Time Zone,Created By Caregiver,_activityKey,Photo,Profile Name," +
            "[Vaccine] Vaccine,[Bottle Feed] Volume,[Bottle Feed] Volume Unit,[Baby First] Baby First," +
            "[Growth] Weight,[Growth] Weight Unit"

    private fun line(
        type: String,
        key: String,
        rest: String,
    ) = "$type,1797538380000,Europe/Athens,Sam,$key,$rest"

    private val profile = line("Profile", "p1", ",Mia,,,,")
    private val vaccine = line("Vaccine", "k1", "leg.jpg,,MMR,,,")
    private val first = line("Baby First", "k2", "smile.jpg,,,,,First smile")
    private val bottle = line("Bottle Feed", "k3", ",,,80,ML,")
    private val growth = line("Growth", "k4", ",,,,,,5.24,KG")
    private val sleep = line("Sleep", "k5", ",,,,,")

    private fun nara(vararg lines: String) = readNaraExport((listOf(header) + lines).joinToString("\n"))

    private fun ImportFlow.summary() = (state.value.step as ImportStep.Summary).summary

    private fun flowTest(body: suspend CoroutineScope.(ImportFlow) -> Unit) =
        runTest(UnconfinedTestDispatcher()) { backgroundScope.body(backgroundScope.flow()) }

    @Test
    fun `the summary says what will come in and what will not`() =
        flowTest { flow ->
            flow.read { nara(profile, vaccine, first, growth, sleep) }
            val summary = flow.summary()
            assertEquals("Mia", summary.babyInFile)
            assertEquals(listOf("Vaccines" to 1, "Growth" to 1, "Memories" to 1), summary.counts)
            assertEquals(3, summary.fresh)
            assertEquals(0, summary.alreadyHere)
            assertEquals(listOf("sleep, not brought in yet" to 1), summary.leftOut)
            assertEquals(1, summary.photos, "the vaccine's photo is not brought in")
            assertTrue(summary.canSave)
            assertFalse(summary.savedCopy, "its photos are not in the file")
            assertEquals(0, table.entries.size, "nothing is saved before the parent says so")
        }

    @Test
    fun `saving brings everything in under one import`() =
        flowTest { flow ->
            flow.read { nara(vaccine, first) }
            flow.save()
            assertEquals(ImportStep.Done(added = 2, broughtBack = 0), flow.state.value.step)
            assertEquals("import-1", table.entries.single().importId)
            assertEquals("import-1", table.memories.single().importId)
            val batch = flow.imports.value.single()
            assertEquals("user-me" to "2026-12-21T20:00:00Z", batch.createdBy to batch.createdAt)
        }

    @Test
    fun `the same file again adds nothing`() =
        flowTest { flow ->
            flow.read { nara(vaccine, first) }
            flow.save()
            flow.read { nara(vaccine, first) }
            assertEquals(0 to 2, flow.summary().fresh to flow.summary().alreadyHere)
            assertEquals(false, flow.summary().canSave)
            flow.save()
            assertEquals(1, flow.imports.value.size)
        }

    @Test
    fun `a later file with more in it adds only what is new`() =
        flowTest { flow ->
            flow.read { nara(vaccine) }
            flow.save()
            flow.read { nara(vaccine, first) }
            assertEquals(1 to 1, flow.summary().fresh to flow.summary().alreadyHere)
            flow.save()
            assertEquals(1 to 1, table.entries.size to table.memories.size)
            assertEquals(2, flow.imports.value.size)
        }

    @Test
    fun `a row changed in the other app since does not change the one here`() =
        flowTest { flow ->
            flow.read { nara(vaccine) }
            flow.save()
            val before = table.entries.toList()
            flow.read { nara(vaccine.replace("MMR", "MenB"), first) }
            flow.save()
            assertEquals(before, table.entries)
        }

    @Test
    fun `undo and bring back change only the import`() =
        flowTest { flow ->
            flow.read { nara(vaccine) }
            flow.save()
            flow.undo("import-1")
            assertEquals(
                "2026-12-21T20:00:00Z",
                flow.imports.value
                    .single()
                    .undoneAt,
            )
            flow.bringBack("import-1")
            assertNull(
                flow.imports.value
                    .single()
                    .undoneAt,
            )
            assertEquals(1, table.entries.size)
        }

    @Test
    fun `the file of an undone import brings it back and adds only the rest`() =
        flowTest { flow ->
            flow.read { nara(vaccine) }
            flow.save()
            flow.undo("import-1")
            flow.read { nara(vaccine, first) }
            val summary = flow.summary()
            assertEquals(Triple(1, 0, 1), Triple(summary.fresh, summary.alreadyHere, summary.comingBack))
            flow.save()
            assertEquals(ImportStep.Done(added = 1, broughtBack = 1), flow.state.value.step)
            assertEquals(1, table.entries.size)
            assertTrue(flow.imports.value.all { it.undoneAt == null })
        }

    // Issue 138: a file with one record of an undone import brings back all of that import, so it says so.
    @Test
    fun `the summary counts everything an undone import brings back, in the file or not`() =
        flowTest { flow ->
            flow.read { nara(vaccine, growth, first) }
            flow.save()
            flow.undo("import-1")
            flow.read { nara(vaccine) }
            val summary = flow.summary()
            assertEquals(listOf(0, 0, 3, 2), with(summary) { listOf(fresh, alreadyHere, comingBack, notInFile) })
            flow.save()
            assertEquals(ImportStep.Done(added = 0, broughtBack = 3), flow.state.value.step)
        }

    @Test
    fun `only bringing back makes no new import`() =
        flowTest { flow ->
            flow.read { nara(vaccine) }
            flow.save()
            flow.undo("import-1")
            flow.read { nara(vaccine) }
            assertTrue(flow.summary().canSave)
            flow.save()
            assertEquals(listOf("import-1"), flow.imports.value.map { it.id })
            assertNull(
                flow.imports.value
                    .single()
                    .undoneAt,
            )
        }

    @Test
    fun `bottles that do not say their milk wait for the parent's answer`() =
        flowTest { flow ->
            flow.read { nara(bottle) }
            assertEquals(1, flow.summary().unsaidMilk)
            assertEquals(false, flow.summary().canSave)
            flow.save()
            assertEquals(0, table.entries.size)
            flow.answer(LoggedMilk.EXPRESSED)
            assertTrue(flow.summary().canSave)
            flow.save()
            assertTrue("expressed" in table.entries.single().details)
        }

    @Test
    fun `bottles already here are not asked about again`() =
        flowTest { flow ->
            flow.read { nara(bottle) }
            flow.answer(LoggedMilk.FORMULA)
            flow.save()
            flow.read { nara(bottle, vaccine) }
            assertEquals(0, flow.summary().unsaidMilk)
        }

    /** A record logged by hand in this app, [minutes] after the file's. */
    private fun byHand(
        entry: Entry,
        minutes: Long = 5,
    ) {
        val at = LocalDateTime.ofInstant(Instant.ofEpochMilli(1797538380000), ZoneOffset.UTC).plusMinutes(minutes)
        val row = entry.toRow(Context(), ZoneOffset.UTC)
        table.entries += row.copy(occurredAt = at.toInstant(ZoneOffset.UTC).toString())
    }

    private val mmr = Entry.Vaccine(LocalDateTime.of(2026, 1, 1, 0, 0), YOU, "MMR", id = "mine")
    private val feed = Entry.Bottle(LocalDateTime.of(2026, 1, 1, 0, 0), YOU, 80, LoggedMilk.EXPRESSED, id = "feed")

    @Test
    fun `a record also logged here is pointed out and left out`() =
        flowTest { flow ->
            byHand(mmr)
            flow.read { nara(vaccine, first) }
            val summary = flow.summary()
            assertEquals(
                "mine",
                summary.doubles
                    .single()
                    .here.id,
            )
            assertEquals(listOf("Vaccines" to 1, "Memories" to 1), summary.counts, "everything new in the file")
            assertEquals(1, summary.fresh, "only the memory comes in")
            flow.save()
            assertEquals(ImportStep.Done(added = 1, broughtBack = 0, leftOut = 1), flow.state.value.step)
            assertEquals(listOf("mine"), table.entries.map { it.id })
        }

    @Test
    fun `the parent can add a likely double, and change their mind`() =
        flowTest { flow ->
            byHand(mmr)
            flow.read { nara(vaccine) }
            val id =
                flow
                    .summary()
                    .doubles
                    .single()
                    .id
            assertEquals(false, flow.summary().canSave, "nothing is left to bring in")
            flow.leaveOut(id, false)
            assertEquals(1, flow.summary().fresh)
            flow.leaveOut(id, true)
            assertEquals(0, flow.summary().fresh)
            flow.leaveOut(id, false)
            flow.save()
            assertEquals(ImportStep.Done(added = 1, broughtBack = 0), flow.state.value.step)
            assertEquals(2, table.entries.size)
        }

    @Test
    fun `a double left out is asked about again the next time`() =
        flowTest { flow ->
            byHand(mmr)
            flow.read { nara(vaccine, first) }
            flow.save()
            flow.read { nara(vaccine, first) }
            assertEquals(1 to 1, flow.summary().doubles.size to flow.summary().alreadyHere)
        }

    @Test
    fun `the milk of a bottle that is left out is not asked`() =
        flowTest { flow ->
            byHand(feed)
            flow.read { nara(bottle, vaccine) }
            assertEquals(0, flow.summary().milkToAsk)
            assertTrue(flow.summary().canSave)
            val id =
                flow
                    .summary()
                    .doubles
                    .single()
                    .id
            flow.leaveOut(id, false)
            assertEquals(1, flow.summary().milkToAsk)
            assertEquals(false, flow.summary().canSave)
            flow.leaveOut(id, true)
            flow.save()
            assertEquals(ImportStep.Done(added = 1, broughtBack = 0, leftOut = 1), flow.state.value.step)
        }

    // The file itself has both records, so the one here cannot be the other one.
    @Test
    fun `a record here that the file also has makes no other record a double`() =
        flowTest { flow ->
            flow.read { nara(vaccine) }
            flow.save()
            flow.read { nara(vaccine, vaccine.replace("k1", "k9")) }
            assertEquals(1 to 0, flow.summary().fresh to flow.summary().doubles.size)
        }

    @Test
    fun `a record of an undone import makes nothing a double`() =
        flowTest { flow ->
            flow.read { nara(vaccine) }
            flow.save()
            flow.undo("import-1")
            flow.read { nara(vaccine.replace("k1", "k9")) }
            assertEquals(1 to 0, flow.summary().fresh to flow.summary().doubles.size)
        }

    @Test
    fun `a double the other parent brought in meanwhile is not counted as left out`() =
        flowTest { flow ->
            byHand(mmr)
            flow.read { nara(vaccine, first) }
            val id =
                flow
                    .summary()
                    .doubles
                    .single()
                    .id
            table.entries += table.entries.single().copy(id = id, importId = "theirs")
            flow.save()
            assertEquals(ImportStep.Done(added = 1, broughtBack = 0), flow.state.value.step)
        }

    @Test
    fun `another kind of file is refused in words`() =
        flowTest { flow ->
            flow.read { readImportFile("a,b\n1,2".byteInputStream()) }
            assertEquals(ImportState(ImportStep.Choose, NOT_AN_EXPORT), flow.state.value)
        }

    @Test
    fun `a photo chosen as the file is told apart from other files`() =
        flowTest { flow ->
            for (type in listOf("image/jpeg", "image/heic")) {
                flow.read { readImportFile("not text".byteInputStream(), type) }
                assertEquals(ImportState(ImportStep.Choose, A_PHOTO), flow.state.value)
            }
        }

    @Test
    fun `an export file is read whatever type the phone gives it`() =
        flowTest { flow ->
            for (type in listOf("text/csv", "application/octet-stream", null)) {
                val export = listOf(header, first).joinToString("\n").byteInputStream()
                flow.read { readImportFile(export, type) }
                assertEquals(1, flow.summary().fresh)
            }
        }

    @Test
    fun `a file that cannot be opened says so`() =
        flowTest { flow ->
            flow.read { throw IOException("gone") }
            assertEquals(ImportState(ImportStep.Choose, UNREADABLE), flow.state.value)
            assertEquals(listOf("gone"), told.messages)
        }

    @Test
    fun `a phone that cannot save says so and keeps the summary`() =
        flowTest { flow ->
            flow.read { nara(vaccine) }
            table.full = true
            flow.save()
            assertEquals(NOT_SAVED, flow.state.value.message)
            assertTrue(flow.state.value.step is ImportStep.Summary)
            assertEquals(listOf("disk full"), told.messages)
            table.full = false
            flow.save()
            assertEquals(ImportStep.Done(1, 0), flow.state.value.step)
        }

    @Test
    fun `an undo the phone cannot save says so`() =
        flowTest { flow ->
            flow.read { nara(vaccine) }
            flow.save()
            table.full = true
            flow.undo("import-1")
            assertEquals(NOT_CHANGED, flow.state.value.message)
            assertEquals(listOf("disk full"), told.messages)
            assertNull(
                flow.imports.value
                    .single()
                    .undoneAt,
            )
        }

    @Test
    fun `C5 nothing is saved when the parent, family or baby changed since the file was read`() {
        val me = Context()
        val others = listOf(me.copy(authorId = "u2"), me.copy(familyId = "f2"), me.copy(childId = "c2"), null)
        others.forEach { other ->
            flowTest { flow ->
                context.value = Context()
                flow.read { nara(vaccine) }
                context.value = other
                flow.save()
                assertEquals(0, table.entries.size)
                assertEquals(ImportState(ImportStep.Choose, FAMILY_CHANGED), flow.state.value)
            }
        }
    }

    @Test
    fun `C5 nothing is saved when the parent signs out while it is being saved`() =
        flowTest { flow ->
            flow.read { nara(vaccine) }
            table.gate = CompletableDeferred()
            flow.save()
            assertEquals(ImportStep.Saving, flow.state.value.step)
            context.value = null
            table.gate.complete(Unit)
            assertEquals(0, table.entries.size)
            assertEquals(ImportState(ImportStep.Choose, FAMILY_CHANGED), flow.state.value)
        }

    @Test
    fun `C5 a file about two babies is refused, as this family has one`() =
        flowTest { flow ->
            val twins = listOf("$header,_profileKey", "$vaccine,,,baby-1", "$first,,,baby-2")
            flow.read { readNaraExport(twins.joinToString("\n")) }
            assertEquals(ImportState(ImportStep.Choose, SEVERAL_BABIES), flow.state.value)
            flow.read { readNaraExport(twins.take(2).joinToString("\n")) }
            assertEquals(1, flow.summary().fresh, "one baby's file is read")
        }

    @Test
    fun `without a family nothing is read`() =
        flowTest { flow ->
            context.value = null
            flow.read { nara(vaccine) }
            assertEquals(ImportState(ImportStep.Choose, FAMILY_CHANGED), flow.state.value)
        }

    @Test
    fun `signing out while the file is read leaves nothing behind`() =
        flowTest { flow ->
            val opened = CompletableDeferred<ImportFile>()
            flow.read { opened.await() }
            assertEquals(ImportStep.Reading, flow.state.value.step)
            flow.forget()
            opened.complete(nara(vaccine))
            assertEquals(ImportState(), flow.state.value)
        }

    @Test
    fun `only this family's imports are listed`() =
        flowTest { flow ->
            flow.read { nara(vaccine) }
            flow.save()
            assertEquals(1, flow.imports.value.size)
            context.value = Context(familyId = "family-2")
            assertEquals(0, flow.imports.value.size)
            context.value = null
            assertEquals(0, flow.imports.value.size)
        }

    /** Export design, "Bringing a copy back": what is here stays, what was deleted returns, twice adds nothing. */
    @Test
    fun `a saved copy brings back only what is gone`() =
        flowTest { flow ->
            flow.read { nara(vaccine, bottle, first) }
            flow.answer(LoggedMilk.FORMULA)
            flow.save()
            val egg = HealthRow("h1", "family-1", "child-1", "allergy", "Egg", audience = "everyone", authorId = "x")
            table.health += listOf(egg, egg.copy(id = "h2", kind = "condition", name = "Reflux"))
            val saved = ByteArrayOutputStream()
            val baby = CopiedBaby("Mia", LocalDate.of(2026, 10, 16), sex = null)
            FamilyCopy(Context(), baby, table.rows(), LocalDate.of(2026, 12, 21)).writeTo(saved)
            table.entries.removeAll { it.type == "vaccine" }
            table.memories.clear()
            table.health.removeAll { it.id == "h1" }

            flow.read { readImportFile(saved.toByteArray().inputStream()) }
            assertEquals("Mia", flow.summary().babyInFile)
            assertEquals(
                listOf("Vaccines" to 1, "Memories" to 1, "Allergies and conditions" to 1),
                flow.summary().counts,
            )
            assertEquals(2, flow.summary().alreadyHere)
            assertTrue(flow.summary().savedCopy)
            flow.save()
            assertEquals(ImportStep.Done(added = 3, broughtBack = 0, savedCopy = true), flow.state.value.step)
            assertEquals(Triple(2, 1, 2), Triple(table.entries.size, table.memories.size, table.health.size))

            flow.read { readImportFile(saved.toByteArray().inputStream()) }
            assertEquals(0 to 5, flow.summary().fresh to flow.summary().alreadyHere)
        }
}
