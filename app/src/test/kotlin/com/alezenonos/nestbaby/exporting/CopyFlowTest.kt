package com.alezenonos.nestbaby.exporting

import com.alezenonos.nestbaby.logbook.EntryEdit
import com.alezenonos.nestbaby.logbook.EntryRow
import com.alezenonos.nestbaby.logbook.EntryTable
import com.alezenonos.nestbaby.logbook.HealthRow
import com.alezenonos.nestbaby.logbook.HealthTable
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.MemoryEdit
import com.alezenonos.nestbaby.logbook.MemoryRow
import com.alezenonos.nestbaby.logbook.MemoryTable
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.photos.PhotoStore
import com.alezenonos.nestbaby.photos.SavedPhoto
import com.alezenonos.nestbaby.reminders.MemoryKeyValues
import com.alezenonos.nestbaby.reports.ToldFailures
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.time.LocalDate
import java.util.zip.ZipInputStream

/** Saving a copy from the parent's tap to the file: done, failed, and signed out meanwhile. */
@OptIn(ExperimentalCoroutinesApi::class)
class CopyFlowTest {
    @RegisterExtension val told = ToldFailures()

    private data class Context(
        override val authorId: String = "user-me",
        override val familyId: String = "family-1",
        override val childId: String = "child-1",
    ) : LogContext {
        override fun nameOf(userId: String) = "Alex"
    }

    private val asked = mutableListOf<Pair<String, String>>()
    private var gate = CompletableDeferred(Unit)

    // What the memory's photos were called where it was brought in from, as the database holds it.
    private var photoNames: String? = null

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

            override suspend fun update(
                id: String,
                edit: (EntryRow) -> EntryEdit,
            ) = Unit

            override suspend fun switch(
                id: String,
                edit: (EntryRow) -> EntryEdit?,
                next: EntryRow,
            ) = Unit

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
                    val smile = MemoryRow("m", familyId, childId, "First smile", "2026-12-18", null, "user-me")
                    emit(listOf(smile.copy(photoNames = photoNames)))
                }

            override suspend fun insert(row: MemoryRow) = Unit

            override suspend fun update(edit: MemoryEdit) = Unit

            override suspend fun delete(id: String) = Unit
        }

    private val health =
        object : HealthTable {
            override fun rows(
                familyId: String,
                childId: String,
            ): Flow<List<HealthRow>> =
                flow {
                    asked += familyId to childId
                    val egg = HealthRow("h", familyId, childId, "allergy", "Egg", audience = "parents", authorId = "x")
                    emit(listOf(egg))
                }

            override suspend fun insert(row: HealthRow) = Unit

            override suspend fun update(
                id: String,
                changes: Map<String, String?>,
            ) = Unit

            override suspend fun delete(id: String) = Unit
        }

    /** The file the parent picked; [content] is what was in it before, if anything. */
    private class Place(
        var content: ByteArray? = ByteArray(0),
        private val full: Boolean = false,
        override val at: SavedAt = SavedAt.DRIVE,
    ) : CopyPlace {
        override suspend fun isNew() = content?.isEmpty() == true

        override suspend fun write(content: suspend (OutputStream) -> Unit) {
            this.content = ByteArray(1)
            if (full) throw IOException("full")
            this.content = ByteArrayOutputStream().also { content(it) }.toByteArray()
        }

        override suspend fun delete() {
            content = null
        }
    }

    /** The photos of the one memory; [fetch] stands in for getting a full picture, null when that fails. */
    private class Photos : PhotoStore {
        override val canAdd: suspend () -> Boolean = { error("not used") }
        override val photos = MutableStateFlow(emptyMap<String, List<Photo>>())
        override val fullSizes = MutableStateFlow(mapOf("p1" to 2_000_000L, "p2" to 4_000_000L, "p9" to 90_000_000L))
        var loaded = CompletableDeferred(Unit)
        var fetch: suspend (String) -> ByteArray? = { "picture $it".toByteArray() }

        override suspend fun picture(
            id: String,
            size: PhotoSize,
        ) = fetch(id).also { assertEquals(PhotoSize.FULL, size) }

        override val all = suspend { loaded.await().let { photos.value } }

        override fun add(
            memoryId: String,
            picked: List<String>,
        ) = error("not used")

        override suspend fun addSaved(photo: SavedPhoto) = error("not used")

        override fun addToNappy(
            entryId: String,
            picked: String,
        ) = error("not used")

        override fun drop(picked: String) = error("not used")

        override fun remove(ids: Set<String>) = error("not used")

        override suspend fun preview(picked: String) = error("not used")
    }

    private val photos = Photos()
    private val two = mapOf("m" to listOf(Photo("p1", "m"), Photo("p2", "m")))

    private fun Place.pictures(): List<String> =
        ZipInputStream(content!!.inputStream()).use { zip ->
            generateSequence { zip.nextEntry }
                .filter { it.name.startsWith("photos/") }
                .map { zip.readBytes().decodeToString() }
                .toList()
        }

    private val context = MutableStateFlow<LogContext?>(Context())
    private val file = Place()
    private val record = CopyRecord(MemoryKeyValues())
    private val mia = CopiedBaby("Mia", LocalDate.of(2026, 10, 16), sex = null)
    private val done = CopyState.Done(4, LocalDate.of(2026, 12, 19), at = SavedAt.DRIVE)

    private fun flowTest(body: suspend CoroutineScope.(CopyFlow) -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            val tables = LogTables(entries, memories, health)
            val flow = CopyFlow(tables, photos, context, backgroundScope, record) { LocalDate.of(2026, 12, 19) }
            backgroundScope.body(flow)
        }

    @Test
    fun `a saved copy says how many records are in it and when it was saved`() =
        flowTest { flow ->
            assertEquals(CopyState.Ready(), flow.state.value)
            flow.save(mia, file)
            assertEquals(done, flow.state.value)
            assertEquals(List(3) { "family-1" to "child-1" }, asked)
            assertEquals("PK", file.content?.decodeToString(0, 2))
        }

    @Test
    fun `the full photos are in the copy, fetched one by one before the picked file is touched`() =
        flowTest { flow ->
            photos.photos.value = two
            val gates = mapOf("p1" to CompletableDeferred<Unit>(), "p2" to CompletableDeferred())
            photos.fetch = { id -> gates.getValue(id).await().let { "picture $id".toByteArray() } }
            flow.save(mia, file)
            assertEquals(CopyState.Saving(photo = 1, of = 2), flow.state.value)
            gates.getValue("p1").complete(Unit)
            assertEquals(CopyState.Saving(photo = 2, of = 2), flow.state.value)
            assertEquals(0, file.content?.size)
            gates.getValue("p2").complete(Unit)
            assertEquals(done.copy(photos = 2), flow.state.value)
            assertEquals(listOf("picture p1", "picture p2"), file.pictures())
        }

    @Test
    fun `a photo that cannot be fetched is counted, and the rest is saved`() =
        flowTest { flow ->
            photos.photos.value = two
            photos.fetch = { id -> "picture $id".toByteArray().takeIf { id == "p2" } }
            flow.save(mia, file)
            assertEquals(done.copy(photos = 1, missing = 1), flow.state.value)
            assertEquals(1 to 1, (flow.state.value as CopyState.Done).let { it.photos to it.missing })
            assertEquals(listOf("picture p2"), file.pictures())
        }

    @Test
    fun `a photo whose file cannot be read is counted too, and the rest is saved`() =
        flowTest { flow ->
            photos.photos.value = two
            photos.fetch = { id -> if (id == "p1") throw IOException("unreadable") else ByteArray(1) }
            flow.save(mia, file)
            assertEquals(done.copy(photos = 1, missing = 1), flow.state.value)
            assertEquals(listOf("unreadable"), told.messages)
        }

    /** Its records were brought back from a saved copy, its photos were not: they are still only in that copy. */
    @Test
    fun `older copies are still needed while a memory names a photo that is not on this phone`() =
        flowTest { flow ->
            photos.photos.value = mapOf("m" to listOf(Photo("p1", "m", sourceName = "a.jpg")))
            photoNames = """["a.jpg","b.jpg"]"""
            flow.save(mia, file)
            assertEquals(done.copy(photos = 1, olderNeeded = true), flow.state.value)

            photoNames = """["a.jpg"]"""
            flow.save(mia, file)
            assertEquals(done.copy(photos = 1), flow.state.value)
        }

    /** Design, "The reminder": only what a copy away from this phone really holds counts. */
    @Test
    fun `the photos in a saved copy are remembered, those left out of it are not`() =
        flowTest { flow ->
            photos.photos.value = two
            photos.fetch = { id -> ByteArray(1).takeIf { id == "p2" } }
            flow.save(mia, file)
            assertEquals(setOf("p2"), record.state.value.ids)
        }

    @Test
    fun `a copy on this phone does not count, and the reminder is back in a week`() =
        flowTest { flow ->
            photos.photos.value = two
            flow.save(mia, Place(at = SavedAt.THIS_PHONE))
            val here = done.copy(photos = 2, at = SavedAt.THIS_PHONE, remind = true)
            assertEquals(here, flow.state.value)
            assertEquals(2, flow.size.first().new)
            assertEquals(LocalDate.of(2026, 12, 26), record.state.value.quietUntil)

            flow.save(mia, file)
            flow.save(mia, Place(at = SavedAt.THIS_PHONE))
            assertEquals(here.copy(remind = false), flow.state.value, "a copy elsewhere has them all")
            assertEquals(0, flow.size.first().new)
        }

    @Test
    fun `a new copy that failed changes nothing about what is remembered`() =
        flowTest { flow ->
            photos.photos.value = two
            flow.save(mia, file)
            val before = record.state.value
            flow.save(mia, Place(full = true))
            assertEquals(before, record.state.value)
        }

    @Test
    fun `when saving over an older copy fails, that one may be damaged and counts no more`() =
        flowTest { flow ->
            photos.photos.value = two
            flow.save(mia, file)
            flow.save(mia, Place(content = ByteArray(9), full = true, at = SavedAt.THIS_PHONE))
            assertEquals(setOf("p1", "p2"), record.state.value.ids, "the one elsewhere was not touched")
            flow.save(mia, Place(content = ByteArray(9), full = true))
            assertEquals(CopiedPhotos(), record.state.value)
        }

    @Test
    fun `before saving, it says how many photos there are, how many are new, and about how large they are`() =
        flowTest { flow ->
            assertEquals(CopySize(photos = 0, new = 0, bytes = 0), flow.size.first())
            val more = listOf(Photo("p3", "m", here = false), Photo("p4", "m", here = false, gone = true))
            photos.photos.value = mapOf("m" to two.getValue("m") + more)
            record.saved(listOf("p1"), LocalDate.of(2026, 12, 1))
            // The third is not here yet: it is taken to be as large as the others. Nothing can fetch the fourth.
            assertEquals(CopySize(photos = 3, new = 1, bytes = 9_000_000), flow.size.first())
            photos.fullSizes.value = emptyMap()
            assertEquals(CopySize(photos = 3, new = 0, bytes = 0), flow.size.first())
            context.value = null
            assertEquals(CopySize(), flow.size.first())
        }

    @Test
    fun `a full photo that arrives after its small one is counted at once`() =
        flowTest { flow ->
            photos.photos.value = two
            photos.fullSizes.value = mapOf("p1" to 2_000_000L)
            val seen = mutableListOf<Int>()
            launch { flow.size.collect { seen += it.new } }
            photos.fullSizes.value += "p2" to 4_000_000L
            assertEquals(listOf(1, 2), seen)
        }

    @Test
    fun `photos of a memory that is no longer shown are not asked for, because no copy holds them`() =
        flowTest { flow ->
            photos.photos.value = two + ("undone" to listOf(Photo("p9", "undone")))
            assertEquals(CopySize(photos = 2, new = 2, bytes = 6_000_000), flow.size.first())
        }

    @Test
    fun `right after the app starts, a copy waits for the photos instead of being without them`() =
        flowTest { flow ->
            photos.loaded = CompletableDeferred()
            flow.save(mia, file)
            assertEquals(CopyState.Saving(), flow.state.value)
            photos.photos.value = two
            photos.loaded.complete(Unit)
            assertEquals(done.copy(photos = 2), flow.state.value)
        }

    @Test
    fun `signing out while photos are fetched leaves an older file whole and takes a new one away`() {
        listOf(Place(), Place("last month".toByteArray())).forEach { place ->
            val before = place.content?.size
            context.value = Context()
            photos.photos.value = two
            val gate = CompletableDeferred<Unit>()
            photos.fetch = { gate.await().let { ByteArray(1) } }
            flowTest { flow ->
                flow.save(mia, place)
                context.value = null
                flow.forget()
                gate.complete(Unit)
                assertEquals(CopyState.Ready(), flow.state.value)
                if (before == 0) assertNull(place.content) else assertEquals(before, place.content?.size)
            }
        }
    }

    @Test
    fun `signing out while photos are written never leaves a copy that looks whole`() =
        flowTest { flow ->
            photos.photos.value = two
            var asked = 0
            photos.fetch = {
                if (++asked == 3) context.value = null
                yield()
                ByteArray(1)
            }
            flow.save(mia, file)
            assertEquals(CopyState.Ready(NOT_COPIED), flow.state.value)
            assertNull(file.content)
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
                assertEquals(CopyState.Saving(), flow.state.value)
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
            assertEquals(CopyState.Saving(), flow.state.value)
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
