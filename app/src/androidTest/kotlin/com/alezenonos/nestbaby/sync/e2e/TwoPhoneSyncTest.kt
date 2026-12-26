package com.alezenonos.nestbaby.sync.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.alezenonos.nestbaby.BuildConfig
import com.alezenonos.nestbaby.family.FamilyAnswer
import com.alezenonos.nestbaby.family.FamilyResult
import com.alezenonos.nestbaby.family.logContexts
import com.alezenonos.nestbaby.importing.ImportBatch
import com.alezenonos.nestbaby.importing.ImportChanges
import com.alezenonos.nestbaby.importing.readNaraExport
import com.alezenonos.nestbaby.importing.toRows
import com.alezenonos.nestbaby.logbook.ANOTHER_APP
import com.alezenonos.nestbaby.logbook.DatabaseEntryStore
import com.alezenonos.nestbaby.logbook.DatabaseMemoryStore
import com.alezenonos.nestbaby.logbook.DoseUnit
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.FeedTimer
import com.alezenonos.nestbaby.logbook.Festive
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.NappyKind
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.openFeeds
import com.alezenonos.nestbaby.logbook.toEntry
import com.alezenonos.nestbaby.logbook.withId
import com.alezenonos.nestbaby.photos.FamilyPhotos
import com.alezenonos.nestbaby.photos.KeystoreSafe
import com.alezenonos.nestbaby.photos.PhotoFiles
import com.alezenonos.nestbaby.photos.PhotoParts
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.photos.PhotosOwner
import com.alezenonos.nestbaby.photos.Picture
import com.alezenonos.nestbaby.photos.PictureReader
import com.alezenonos.nestbaby.photos.SavedPhoto
import com.alezenonos.nestbaby.sync.BackendConfig
import com.alezenonos.nestbaby.sync.RejectedChange
import com.alezenonos.nestbaby.sync.SignOutGuard
import com.alezenonos.nestbaby.sync.backend.Backend
import com.alezenonos.nestbaby.sync.backend.BackendPhotos
import com.alezenonos.nestbaby.sync.backend.PowerSyncEntryTable
import com.alezenonos.nestbaby.sync.backend.PowerSyncImportTable
import com.alezenonos.nestbaby.sync.backend.PowerSyncMemoryTable
import com.alezenonos.nestbaby.sync.backend.PowerSyncPhotoTable
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The sync proof from the sync design: two phones, one family, against the real backend and sync
 * service. Both "phones" run in this one test process, each with its own sign-in and on-device
 * database.
 *
 * Needs the backend settings (see app/build.gradle.kts) and two confirmed test accounts, passed as
 * instrumentation arguments syncTestEmailA, syncTestPasswordA, syncTestEmailB, syncTestPasswordB.
 * Account A owns the test family; B is added to it the first time the test runs. Because an
 * account can be in one family only and nothing removes a parent yet, a first-time join cannot be
 * repeated on every run: the family tests check the answers the app gets once both are in it.
 */
@RunWith(AndroidJUnit4::class)
class TwoPhoneSyncTest {
    private val scope = CoroutineScope(SupervisorJob())
    private lateinit var phoneA: Backend
    private lateinit var phoneB: Backend
    private lateinit var familyId: String
    private lateinit var childId: String

    // What each test writes to the live test family, removed from the server after the test even when it
    // fails part-way, so no test entry is left for the people who use that family (issue #76).
    private val writtenEntries = mutableListOf<String>()
    private val writtenMemories = mutableListOf<String>()

    @Before
    fun signInBothPhones() =
        runBlocking<Unit> {
            val args = InstrumentationRegistry.getArguments()

            fun arg(name: String) = requireNotNull(args.getString(name)) { "Missing instrumentation argument $name" }
            val config =
                requireNotNull(
                    BackendConfig.from(
                        BuildConfig.SUPABASE_URL,
                        BuildConfig.SUPABASE_PUBLISHABLE_KEY,
                        BuildConfig.POWERSYNC_URL,
                    ),
                ) { "Backend settings are missing from the build" }
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            phoneA = Backend(context, config, "phone-a.db", MemorySessionManager())
            phoneB = Backend(context, config, "phone-b.db", MemorySessionManager())
            phoneA.start(scope)
            phoneB.start(scope)
            phoneA.signIn(arg("syncTestEmailA"), arg("syncTestPasswordA"))
            phoneB.signIn(arg("syncTestEmailB"), arg("syncTestPasswordB"))
            familyId = testFamilyOf(phoneA, phoneB)
            // Names each phone's sync state on a timeout, so a failure says why (for example a
            // refused sign-in token) rather than only that time ran out.
            withTimeoutOrNull(SYNC_WAIT) {
                phoneA.database.waitForFirstSync()
                phoneB.database.waitForFirstSync()
            } ?: throw AssertionError(
                "First sync did not finish. A: ${phoneA.database.currentStatus}, B: ${phoneB.database.currentStatus}",
            )
            childId = waitFor("the baby to reach phone B") { phoneB.childOf(familyId) }
        }

    @After
    fun tearDown() =
        runBlocking<Unit> {
            try {
                try {
                    removeFromThePhones()
                } finally {
                    removeFromTheServer()
                }
            } finally {
                scope.cancel()
                phoneA.database.close()
                phoneB.database.close()
            }
        }

    // First on each phone: a write that a failed test left in a phone's upload queue (phone A offline,
    // say) would otherwise upload after the clean-up, when no record of its id is left. Deleting it on
    // the phone and draining the queue sends the delete instead. C7 signs phone A out, which clears it.
    private suspend fun removeFromThePhones() {
        if (writtenEntries.isEmpty() && writtenMemories.isEmpty()) return
        for ((name, phone) in listOf("A" to phoneA, "B" to phoneB)) {
            if (phone.client.auth.currentSessionOrNull() == null) continue
            writtenEntries.forEach { phone.database.execute("DELETE FROM entry WHERE id = ?", listOf(it)) }
            writtenMemories.forEach { phone.database.execute("DELETE FROM memory WHERE id = ?", listOf(it)) }
            phone.connect()
            waitFor("phone $name to upload its clean-up") { phone.pendingCount().takeIf { it == 0 } }
        }
    }

    // Then on the server, as a backstop, through phone B: it stays signed in in every test. Deleting a
    // row that is already gone does nothing, and the server keeps a deleted id from coming back.
    private suspend fun removeFromTheServer() {
        if (writtenEntries.isNotEmpty()) {
            phoneB.client.postgrest
                .from("entry")
                .delete { filter { isIn("id", writtenEntries) } }
        }
        if (writtenMemories.isNotEmpty()) {
            phoneB.client.postgrest
                .from("memory")
                .delete { filter { isIn("id", writtenMemories) } }
        }
    }

    @Test
    fun `C4_anEntryLoggedOfflineReachesTheOtherPhone`() =
        runBlocking<Unit> {
            val id = UUID.randomUUID().toString().also { writtenEntries += it }
            phoneA.disconnect()
            phoneA.logBottle(id)
            delay(OFFLINE_PAUSE)
            assertEquals("phone B must not see it while A is offline", 0, phoneB.entryCount(id))

            phoneA.connect()
            waitFor("phone B to show the entry") { phoneB.entryCount(id).takeIf { it == 1 } }

            phoneA.database.execute("DELETE FROM entry WHERE id = ?", listOf(id))
            waitFor<Int>("the delete to reach phone B") { phoneB.entryCount(id).takeIf { it == 0 } }
        }

    @Test
    fun `C4_aDeleteWinsOverAnEditMadeOffline`() =
        runBlocking<Unit> {
            val id = UUID.randomUUID().toString().also { writtenEntries += it }
            phoneA.logBottle(id)
            waitFor("phone B to show the entry") { phoneB.entryCount(id).takeIf { it == 1 } }

            phoneB.disconnect()
            phoneB.database.execute("UPDATE entry SET details = ? WHERE id = ?", listOf("""{"amount_ml":90}""", id))
            phoneA.database.execute("DELETE FROM entry WHERE id = ?", listOf(id))
            waitFor("phone A to upload the delete") { phoneA.pendingCount().takeIf { it == 0 } }

            phoneB.connect()
            waitFor("phone B to drop the entry") { phoneB.entryCount(id).takeIf { it == 0 } }
            waitFor("phone B to finish uploading") { phoneB.pendingCount().takeIf { it == 0 } }
            delay(OFFLINE_PAUSE)
            assertEquals("the late edit must not bring the entry back", 0, phoneA.entryCount(id))
        }

    @Test
    fun `C4_aChangeTheServerRefusesIsUndoneAndReported`() =
        runBlocking<Unit> {
            val id = UUID.randomUUID().toString().also { writtenEntries += it }
            // The server only accepts the first release's entry types.
            phoneA.database.execute(
                "INSERT INTO entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id) " +
                    "VALUES (?, ?, ?, 'sleep', ?, 'Europe/Nicosia', '{}', ?)",
                listOf(id, familyId, childId, Instant.now().toString(), phoneA.userId()),
            )
            val rejected: RejectedChange =
                withTimeout(SYNC_WAIT) { phoneA.rejectedChanges.events.first { it.id == id } }
            assertEquals("entry", rejected.table)
            assertEquals("23514", rejected.errorCode)
            waitFor<Int>("phone A to undo the refused entry") { phoneA.entryCount(id).takeIf { it == 0 } }
        }

    @Test
    fun `C3_aMedicineLoggedOnOnePhoneShowsOnTheOtherWithItsDose`() =
        runBlocking<Unit> {
            val dose = Entry.Medicine(LocalDateTime.now().withNano(0), YOU, "Calpol test", "2.5", DoseUnit.ML)
            writtenEntries += dose.id
            phoneA.entryStore().add(dose)
            val onB =
                waitFor("phone B to show the dose") {
                    phoneB
                        .entryStore()
                        .book.value
                        .find(dose.id)
                }
            assertEquals("2.5 ml", onB.detail)
            assertEquals("Medicine · Calpol test", onB.title)
            assertEquals("Parent A", onB.by)
            assertEquals(dose.at, onB.at)
            phoneA.entryStore().delete(dose.id)
            goneFromTheServer(dose.id)
        }

    // Design (2026-12-19-memories-and-shared-timer-design.md): a feed timed on one phone shows on the other,
    // which can stop it; the minutes are worked out at the stop, a part minute counting as whole.
    @Test
    fun `C4_aFeedStartedOnOnePhoneIsStoppedOnTheOther`() =
        runBlocking<Unit> {
            val started = LocalDateTime.now().withNano(0).minusMinutes(5)
            // Saved as the timer saves a start; the timer itself would reopen a feed a failed run left open.
            val open = Entry.Breastfeed(started, YOU, Side.LEFT, null)
            writtenEntries += open.id
            phoneA.entryStore().add(open)
            val onB =
                waitFor("phone B to show the feed in progress") {
                    phoneB
                        .entryStore()
                        .book.value
                        .openFeeds()
                        .firstOrNull { it.id == open.id }
                }
            assertEquals("Parent A", onB.by)
            assertEquals(started, onB.at)
            FeedTimer(phoneB.entryStore()).stop(onB, started.plusMinutes(4).plusSeconds(30))
            val stopped =
                waitFor("phone A to show the feed stopped") {
                    (
                        phoneA
                            .entryStore()
                            .book.value
                            .find(open.id) as? Entry.Breastfeed
                    )?.takeIf { !it.running }
                }
            assertEquals(5, stopped.minutes)
            assertEquals(started.plusMinutes(4).plusSeconds(30), stopped.ended)
            assertTrue(
                phoneA
                    .entryStore()
                    .book.value
                    .openFeeds()
                    .none { it.id == open.id },
            )
            phoneA.entryStore().delete(open.id)
            goneFromTheServer(open.id)
        }

    // Issue 139: a feed the other parent deletes leaves this phone's timer, and the next one is saved.
    @Test
    fun `C4_aRunningFeedDeletedOnTheOtherPhoneLeavesTheTimer`() =
        runBlocking<Unit> {
            val store = phoneA.entryStore()
            val timer = FeedTimer(store)
            val seeing = scope.launch { store.book.collect(timer::seen) }
            val now = LocalDateTime.now().withNano(0)
            val first = timer.start(Side.LEFT, now)
            writtenEntries += first.id
            waitFor("phone B to show the feed") {
                phoneB
                    .entryStore()
                    .book.value
                    .find(first.id)
            }
            phoneB.entryStore().delete(first.id)
            waitFor("phone A's timer to let the feed go") {
                Unit.takeIf { timer.current(store.book.value, first.id)?.id != first.id }
            }
            val next = timer.start(Side.RIGHT, now.plusSeconds(1))
            writtenEntries += next.id
            waitFor("phone B to show the next feed") {
                phoneB
                    .entryStore()
                    .book.value
                    .find(next.id)
            }
            seeing.cancel()
            store.delete(next.id)
            goneFromTheServer(next.id)
        }

    // Issue 142: the side that ended and the one that began reach the other parent together.
    @Test
    fun `C4_aSwitchOfSideShowsOnTheOtherPhoneWithOnlyTheNewSideRunning`() =
        runBlocking<Unit> {
            val began = LocalDateTime.now().withNano(0).minusMinutes(5)
            val left = Entry.Breastfeed(began, YOU, Side.LEFT, null)
            writtenEntries += left.id
            phoneA.entryStore().add(left)
            val right = FeedTimer(phoneA.entryStore()).switch(left, Side.RIGHT, began.plusMinutes(3))
            writtenEntries += right.id
            val book =
                waitFor("phone B to show the new side") {
                    phoneB
                        .entryStore()
                        .book.value
                        .takeIf { it.find(right.id) != null }
                }
            assertTrue((book.find(right.id) as Entry.Breastfeed).running)
            assertEquals(3, (book.find(left.id) as Entry.Breastfeed).minutes)
            listOf(left, right).forEach { phoneA.entryStore().delete(it.id) }
            listOf(left, right).forEach { goneFromTheServer(it.id) }
        }

    // Issue 188: two right sides were left running.
    @Test
    fun `C4_aSideSwitchedOnBothPhonesWhileApartLeavesOneRunning`() =
        runBlocking<Unit> {
            val began = LocalDateTime.now().withNano(0).minusMinutes(9)
            val left = Entry.Breastfeed(began, YOU, Side.LEFT, null)
            writtenEntries += left.id
            phoneA.entryStore().add(left)
            val onB = waitFor("phone B to show the feed") { phoneB.shownEntry(left.id) as? Entry.Breastfeed }

            phoneA.disconnect()
            phoneB.disconnect()
            val right = FeedTimer(phoneA.entryStore()).switch(left, Side.RIGHT, began.plusMinutes(3))
            val again = FeedTimer(phoneB.entryStore()).switch(onB, Side.RIGHT, began.plusMinutes(5))
            writtenEntries += listOf(right.id, again.id)
            // Each switch is two changes: one side's end and the other's start.
            waitFor("both phones to hold their switch") {
                (phoneA.pendingCount() to phoneB.pendingCount()).takeIf { it == 2 to 2 }
            }
            phoneA.connect()
            waitFor("phone A to upload its switch") { phoneA.pendingCount().takeIf { it == 0 } }
            phoneB.connect()
            waitFor("phone B to upload its switch") { phoneB.pendingCount().takeIf { it == 0 } }

            for ((name, phone) in listOf("A" to phoneA, "B" to phoneB)) {
                val book = phone.bookOnceEnded(left.id, minutes = 3, name)
                val sides = book.entries.filterIsInstance<Entry.Breastfeed>().filter { !it.at.isBefore(began) }
                assertEquals(listOf(right.id), sides.filter { it.running }.map { it.id })
                assertEquals(began.plusMinutes(3), book.find(right.id)?.at)
            }
            listOf(left, right).forEach { phoneA.entryStore().delete(it.id) }
            listOf(left, right).forEach { goneFromTheServer(it.id) }
        }

    // Issue 204: the owner decided that the stop wins.
    @Test
    fun `C4_aFeedStoppedOnOnePhoneStaysStoppedWhenTheOtherSwitchedItOffline`() =
        runBlocking<Unit> {
            val began = LocalDateTime.now().withNano(0).minusMinutes(9)
            val left = Entry.Breastfeed(began, YOU, Side.LEFT, null)
            writtenEntries += left.id
            phoneA.entryStore().add(left)
            val onB = waitFor("phone B to show the feed") { phoneB.shownEntry(left.id) as? Entry.Breastfeed }

            phoneB.disconnect()
            val right = FeedTimer(phoneB.entryStore()).switch(onB, Side.RIGHT, began.plusMinutes(5))
            writtenEntries += right.id
            waitFor("phone B to hold its switch") { phoneB.pendingCount().takeIf { it == 2 } }
            FeedTimer(phoneA.entryStore()).stop(left, began.plusMinutes(3))
            waitFor("phone A to upload its stop") { phoneA.pendingCount().takeIf { it == 0 } }
            phoneB.connect()
            waitFor("phone B to upload its switch") { phoneB.pendingCount().takeIf { it == 0 } }

            for ((name, phone) in listOf("A" to phoneA, "B" to phoneB)) {
                assertNull(phone.bookOnceEnded(left.id, minutes = 3, name).find(right.id))
            }
        }

    @Test
    fun `C1_aMemoryWrittenOnOnePhoneShowsOnTheOther`() =
        runBlocking<Unit> {
            val contextA = MutableStateFlow(phoneA.testContext(familyId, childId))
            val storeA = DatabaseMemoryStore(PowerSyncMemoryTable(phoneA.database), contextA, scope)
            val contextB = MutableStateFlow(phoneB.testContext(familyId, childId))
            val storeB = DatabaseMemoryStore(PowerSyncMemoryTable(phoneB.database), contextB, scope)
            val written = Memory("Memory sync test", LocalDate.now(), YOU, "Written on phone A.")
            val memory = written.copy(festive = Festive.CHRISTMAS)
            writtenMemories += memory.id
            storeA.add(memory)
            val onB = waitFor("phone B to show A's memory") { storeB.memories.value.withId(memory.id) }
            assertEquals(listOf("Parent A", "Written on phone A."), listOf(onB.by, onB.note))
            assertEquals(Festive.CHRISTMAS, onB.festive)
            storeB.update(onB.copy(note = "Changed on phone B.", festive = null), by = YOU, original = onB)
            val changed =
                waitFor("phone A to show B's change") {
                    storeA.memories.value
                        .withId(memory.id)
                        ?.takeIf { it.changedBy == "Parent B" }
                }
            assertEquals(listOf("Memory sync test", "Changed on phone B."), listOf(changed.title, changed.note))
            assertNull(changed.festive)
            storeA.delete(memory.id)
            waitFor("phone B to show the memory deleted") {
                Unit.takeIf { storeB.memories.value.withId(memory.id) == null }
            }
        }

    // Design (2026-12-23-photos-on-memories-design.md): a photo added on one phone opens on the other, and only
    // encrypted files are in the store. Deleting the memory removes the photo for both; the hourly clean-up
    // then removes its files, as it does once both phones have the photo.
    @Test
    fun `C1_aPhotoAddedOnOnePhoneOpensOnTheOther`() =
        runBlocking<Unit> {
            val memory = Memory("Photo sync test", LocalDate.now(), YOU)
            writtenMemories += memory.id
            val photosA = phoneA.photos("a")
            val photosB = phoneB.photos("b")
            val contextA = MutableStateFlow(phoneA.testContext(familyId, childId))
            val storeA = DatabaseMemoryStore(PowerSyncMemoryTable(phoneA.database), contextA, scope)
            storeA.add(memory)
            val problem = photosA.addSaved(SavedPhoto(memory.id, "smile.jpg", "picked"))
            assertEquals("adding the photo", null, problem)
            val added = waitFor("phone A to show its photo") { photosA.photos.value[memory.id]?.single() }
            waitFor("phone A to upload the photo") { Unit.takeIf { photosA.of(memory.id)?.waiting == false } }

            // Both copies, without opening it: phone B says it has the photo, and the server may let go of the files.
            val onB = waitFor("phone B to show the photo") { photosB.of(memory.id)?.takeIf { it.here } }
            assertEquals("so phone B does not add it again", "smile.jpg", onB.sourceName)
            assertEquals("the small copy", photosB.picture(added.id, PhotoSize.SMALL)?.let(::String))
            assertEquals("the full copy", photosB.picture(added.id, PhotoSize.FULL)?.let(::String))
            val stored = BackendPhotos(phoneB.client).download("$familyId/${added.id}/full")
            assertTrue("the store has only the encrypted file", stored != null && !String(stored).contains("full copy"))

            storeA.delete(memory.id)
            waitFor("phone B to lose the photo") { Unit.takeIf { photosB.of(memory.id) == null } }
            val gone = BackendPhotos(phoneB.client).download("$familyId/${added.id}/full")
            assertEquals("a deleted photo's file is not served", null, gone)
        }

    // Design (2026-12-26-nappy-photos-design.md): a nappy's photo reaches the other parent, and goes with the nappy.
    @Test
    fun `C1_aNappyPhotoReachesTheOtherPhoneAndGoesWithTheNappy`() =
        runBlocking<Unit> {
            val now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS)
            val nappy = Entry.Nappy(now, YOU, NappyKind.DIRTY, rash = false, note = NAPPY_PHOTO_NOTE)
            writtenEntries += nappy.id
            val photosA = phoneA.photos("a")
            val photosB = phoneB.photos("b")
            val table = PowerSyncEntryTable(phoneA.database)
            val storeA = DatabaseEntryStore(table, MutableStateFlow(phoneA.testContext(familyId, childId)), scope)
            storeA.add(nappy)
            photosA.addToNappy(nappy.id, "picked")
            val onB = waitFor("phone B to have the nappy's photo") { photosB.of(nappy.id)?.takeIf { it.here } }
            assertEquals("the full copy", photosB.picture(onB.id, PhotoSize.FULL)?.let(::String))

            storeA.delete(nappy.id)
            waitFor("phone B to lose the photo") { Unit.takeIf { photosB.of(nappy.id) == null } }
        }

    private fun FamilyPhotos.of(recordId: String) = photos.value[recordId]?.singleOrNull()

    /** This phone's photos, in a folder of its own, with a picker that always gives the same picture. */
    private suspend fun Backend.photos(name: String): FamilyPhotos {
        val folder = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "photos-$name")
        folder.deleteRecursively()
        val files = PhotoFiles(File(folder, "files"))
        val picker =
            object : PictureReader {
                private val picture = Picture("the small copy".toByteArray(), "the full copy".toByteArray())

                override suspend fun read(address: String) = picture

                override suspend fun preview(address: String): ByteArray? = null

                override suspend fun drop(address: String) = Unit
            }
        val parts =
            PhotoParts(
                PowerSyncPhotoTable(database),
                BackendPhotos(client),
                files,
                KeystoreSafe(),
                picker,
                PhotosOwner(File(folder, "owner"), files),
            )
        return FamilyPhotos(parts, MutableStateFlow(testContext(familyId, childId)), scope)
    }

    // Design (2026-12-21-import-design.md): what one parent brings in shows on the other phone, in their
    // family; undoing hides it there, and bringing it back shows it again.
    @Test
    fun `C5_anImportReachesTheOtherPhoneAndCanBeUndone`() =
        runBlocking<Unit> {
            val run = UUID.randomUUID()
            val file =
                "Type,Start Date/time (Epoch),Time Zone,Created By Caregiver,_activityKey,_familyKey," +
                    "[Vaccine] Vaccine,[Baby First] Baby First\n" +
                    "Vaccine,${System.currentTimeMillis()},Europe/Athens,Sam,$run-1,other,Import test,\n" +
                    "Baby First,${System.currentTimeMillis()},Europe/Athens,Sam,$run-2,other,,Import test"
            val contextA = phoneA.testContext(familyId, childId)
            val rows = readNaraExport(file).toRows(contextA, IMPORT_ID, unsaidMilk = null)
            val vaccine = rows.entries.single().id
            val first = rows.memories.single().id
            writtenEntries += vaccine
            writtenMemories += first
            // Nobody may delete an import, so every run uses the same one, left undone and empty.
            val importsA = PowerSyncImportTable(phoneA.database)
            val earlier = importsA.batches(familyId).first().any { it.id == IMPORT_ID }
            val batch = ImportBatch(IMPORT_ID, familyId, phoneA.userId(), Instant.now().toString())
            try {
                importsA.save(ImportChanges(batch.takeUnless { earlier }, rows, setOf(IMPORT_ID)))
                val onB = waitFor("phone B to show the import") { phoneB.shownEntry(vaccine) }
                assertEquals(listOf(ANOTHER_APP, "Import test"), listOf(onB.by, onB.detail))
                assertEquals(familyId, phoneB.familyOfEntry(vaccine))
                val contextB = MutableStateFlow(phoneB.testContext(familyId, childId))
                val memoriesB = DatabaseMemoryStore(PowerSyncMemoryTable(phoneB.database), contextB, scope)
                waitFor("phone B to show the memory") { memoriesB.memories.value.withId(first) }

                importsA.setUndone(IMPORT_ID, Instant.now().toString())
                waitFor("phone B to hide the import") { Unit.takeIf { phoneB.shownEntry(vaccine) == null } }
                assertEquals("undone, not deleted", 1, phoneB.entryCount(vaccine))
                PowerSyncImportTable(phoneB.database).setUndone(IMPORT_ID, null)
                waitFor("phone A to show it again") { phoneA.shownEntry(vaccine) }
            } finally {
                importsA.setUndone(IMPORT_ID, Instant.now().toString())
            }
        }

    private suspend fun Backend.shownEntry(id: String): Entry? =
        PowerSyncEntryTable(database).rows(familyId, childId).first().find { it.id == id }?.toEntry(
            testContext(familyId, childId),
            ZoneId.systemDefault(),
        )

    // Issue 186: the second phone to upload put back the first one's amount.
    @Test
    fun `C4_editsMadeOfflineToDifferentFieldsAreBothKept`() =
        runBlocking<Unit> {
            val dose = Entry.Medicine(LocalDateTime.now().withNano(0), YOU, "Test medicine", "5", DoseUnit.ML)
            writtenEntries += dose.id
            phoneA.entryStore().add(dose)
            val onB =
                waitFor("phone B to show the dose") {
                    phoneB.shownEntry(dose.id) as? Entry.Medicine
                }

            phoneA.disconnect()
            phoneB.disconnect()
            phoneA.entryStore().update(dose.copy(amount = "2"), by = YOU, original = dose)
            phoneB.entryStore().update(onB.copy(name = "Test medicine 2"), by = YOU, original = onB)
            waitFor("both phones to hold their edit") {
                (phoneA.pendingCount() to phoneB.pendingCount()).takeIf { it == 1 to 1 }
            }
            phoneA.connect()
            waitFor("phone A to upload its edit") { phoneA.pendingCount().takeIf { it == 0 } }
            phoneB.connect()

            for ((name, phone) in listOf("A" to phoneA, "B" to phoneB)) {
                waitFor("phone $name to show both edits") {
                    (phone.shownEntry(dose.id) as? Entry.Medicine)
                        ?.takeIf { it.name == "Test medicine 2" && it.amount == "2" && it.unit == DoseUnit.ML }
                }
            }
            phoneA.entryStore().delete(dose.id)
            goneFromTheServer(dose.id)
        }

    @Test
    fun anEditShowsLastChangedByOnTheOtherPhone() =
        runBlocking<Unit> {
            val vaccine = Entry.Vaccine(LocalDateTime.now().withNano(0), YOU, "Test vaccine")
            writtenEntries += vaccine.id
            phoneA.entryStore().add(vaccine)
            val onB =
                waitFor("phone B to show the entry") {
                    phoneB
                        .entryStore()
                        .book.value
                        .find(vaccine.id)
                }
            phoneB.entryStore().update((onB as Entry.Vaccine).copy(name = "Test vaccine 2"), by = YOU)
            val edited =
                waitFor("phone A to show B's edit") {
                    phoneA
                        .entryStore()
                        .book.value
                        .find(vaccine.id)
                        ?.takeIf { it.changedBy == "Parent B" }
                }
            assertEquals("Test vaccine 2", edited.detail)
            assertEquals(YOU, edited.by)
            phoneA.entryStore().delete(vaccine.id)
            goneFromTheServer(vaccine.id)
        }

    @Test
    fun theFamilyFunctionsAnswerTheAppAsTheDesignSays() =
        runBlocking<Unit> {
            // The test family has two parents, so a parent code is refused and a guest code is made.
            assertEquals(FamilyResult.TWO_PARENTS, phoneA.family.createInvitation(familyId).result)
            val invite = phoneA.family.createInvitation(familyId, guest = true)
            assertEquals(FamilyResult.DONE, invite.result)
            val code = requireNotNull(invite.value)
            try {
                assertTrue("an invite code is ten characters without look-alikes", INVITE_CODE.matches(code))
                assertEquals(FamilyResult.NOT_OWNER, phoneB.family.createInvitation(familyId).result)
                // B is in the family already: the code must be refused, not spent.
                assertEquals(FamilyResult.ALREADY_IN_FAMILY, phoneB.family.join(code))
                val second = phoneA.family.createFamily("Second baby", LocalDate.of(2026, 1, 1), sex = null)
                assertEquals(FamilyResult.ALREADY_IN_FAMILY, second.result)
            } finally {
                phoneA.client.postgrest.rpc("revoke_invitation", buildJsonObject { put("code", code) })
            }
        }

    @Test
    fun theOwnerSeesWhenTheInviteEndsAndCanWithdrawIt() =
        runBlocking<Unit> {
            assertEquals(FamilyResult.DONE, phoneA.family.cancelInvite(familyId))
            assertEquals(FamilyAnswer(FamilyResult.DONE, null), phoneA.family.inviteStatus(familyId))
            val before = Instant.now()
            assertEquals(FamilyResult.DONE, phoneA.family.createInvitation(familyId, guest = true).result)
            try {
                val status = phoneA.family.inviteStatus(familyId)
                assertEquals(FamilyResult.DONE, status.result)
                // A code lasts 72 hours from when it is made; a minute either way allows for the clocks.
                val ends = OffsetDateTime.parse(requireNotNull(status.value)).toInstant()
                val expected = before.plus(INVITE_HOURS, ChronoUnit.HOURS)
                val off = kotlin.math.abs(ChronoUnit.SECONDS.between(expected, ends))
                assertTrue("the invite ends $ends, 72 hours after $before", off < SKEW_SECONDS)
                assertEquals(FamilyResult.NOT_OWNER, phoneB.family.inviteStatus(familyId).result)
                assertEquals(FamilyResult.NOT_OWNER, phoneB.family.cancelInvite(familyId))
                assertEquals("a parent who is not the owner withdrew nothing", ends.toString(), endOfInvite())
            } finally {
                assertEquals(FamilyResult.DONE, phoneA.family.cancelInvite(familyId))
            }
            assertEquals(FamilyAnswer(FamilyResult.DONE, null), phoneA.family.inviteStatus(familyId))
        }

    private suspend fun endOfInvite(): String? =
        phoneA.family
            .inviteStatus(familyId)
            .value
            ?.let { OffsetDateTime.parse(it).toInstant().toString() }

    @Test
    fun `C1_bothParentsSeeTheSameFamilyAndLogIntoIt`() =
        runBlocking<Unit> {
            val onA = waitFor("phone A to show the family") { phoneA.familyView(phoneA.userId()).first() }
            val onB =
                waitFor("phone B to show both parents") {
                    phoneB.familyView(phoneB.userId()).first()?.takeIf { it.members.size == 2 }
                }
            assertEquals(listOf(familyId, childId, "Test baby"), listOf(onB.familyId, onB.childId, onB.childName))
            assertEquals(listOf(true, false), listOf(onA.isOwner, onB.isOwner))
            assertEquals(listOf(phoneA.userId(), phoneB.userId()), onB.members.map { it.userId })
            assertEquals(listOf("Parent A", "Parent B"), onB.members.map { it.displayName })

            // The app's own rule for where entries go, following each phone's sign-in and family.
            val logA = phoneA.log()
            val logB = phoneB.log()
            waitFor("both phones' logs to open") { logA.value?.let { logB.value } }
            val storeA = DatabaseEntryStore(PowerSyncEntryTable(phoneA.database), logA, scope)
            val storeB = DatabaseEntryStore(PowerSyncEntryTable(phoneB.database), logB, scope)
            val entry = Entry.Vaccine(LocalDateTime.now().withNano(0), YOU, "Join journey test")
            writtenEntries += entry.id
            storeA.add(entry)
            val seen = waitFor("phone B to show A's entry") { storeB.book.value.find(entry.id) }
            assertEquals("Parent A", seen.by)
            assertEquals(familyId, phoneB.familyOfEntry(entry.id))
            storeA.delete(entry.id)
            goneFromTheServer(entry.id)
        }

    // Issue 90: a parent changes their own name, and the other parent's phone shows it.
    @Test
    fun aNameChangedOnOnePhoneShowsOnTheOther() =
        runBlocking<Unit> {
            try {
                assertEquals(FamilyResult.DONE, phoneB.family.setDisplayName("Μπαμπάς"))
                waitFor<String>("phone A to show B's new name") { phoneA.nameOfB().takeIf { it == "Μπαμπάς" } }
            } finally {
                // The other tests, and the people who use the test family, know B by this name.
                assertEquals(FamilyResult.DONE, phoneB.family.setDisplayName("Parent B"))
            }
            waitFor<String>("phone A to show B's first name again") { phoneA.nameOfB().takeIf { it == "Parent B" } }
        }

    private suspend fun Backend.nameOfB(): String? = familyView(userId()).first()?.nameOf(phoneB.userId())

    @Test
    fun `C7_signingOutClearsThePhonesCopy`() =
        runBlocking<Unit> {
            assertTrue(phoneA.childCount() > 0)
            SignOutGuard(phoneA, { 0 }, phoneA).signOut(discardPending = true)
            waitFor<Int>("phone A's copy to be cleared") { phoneA.childCount().takeIf { it == 0 } }
        }

    // A test's last delete has to reach the server before the phone is closed, or the test entry
    // stays in the live test family: phone B dropping it shows the server has it.
    private suspend fun goneFromTheServer(id: String) {
        waitFor<Int>("the test entry's delete to reach phone B") { phoneB.entryCount(id).takeIf { it == 0 } }
    }

    private suspend fun Backend.logBottle(id: String) {
        database.execute(
            "INSERT INTO entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id) " +
                "VALUES (?, ?, ?, 'bottle', ?, 'Europe/Nicosia', ?, ?)",
            listOf(id, familyId, childId, Instant.now().toString(), """{"amount_ml":120}""", userId()),
        )
    }

    private val stores = mutableMapOf<Backend, DatabaseEntryStore>()

    /** This phone's entries as the app would show them, for the test family. */
    private suspend fun Backend.entryStore(): DatabaseEntryStore {
        stores[this]?.let { return it }
        // Already known, so the store uses it before the test's first write.
        val known = MutableStateFlow(testContext(familyId, childId))
        return DatabaseEntryStore(PowerSyncEntryTable(database), known, scope).also { stores[this] = it }
    }

    /** Where this phone's entries go, as the app works it out. */
    private fun Backend.log(): StateFlow<LogContext?> {
        val contexts = logContexts(authState, ::familyView)
        return contexts.stateIn(scope, SharingStarted.Eagerly, null)
    }

    /** What this phone shows once the breastfeed with [id] has ended at [minutes]. */
    private suspend fun Backend.bookOnceEnded(
        id: String,
        minutes: Int,
        name: String,
    ) = waitFor("phone $name to show the end of the feed") {
        entryStore().book.value.takeIf { (it.find(id) as? Entry.Breastfeed)?.minutes == minutes }
    }

    private suspend fun <T : Any> waitFor(
        what: String,
        timeout: Duration = SYNC_WAIT,
        check: suspend () -> T?,
    ): T =
        try {
            withTimeout(timeout) {
                var result = check()
                while (result == null) {
                    delay(POLL)
                    result = check()
                }
                result
            }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            throw AssertionError(
                "Timed out waiting for $what. A: ${phoneA.database.currentStatus}, B: ${phoneB.database.currentStatus}",
                e,
            )
        }

    private companion object {
        val SYNC_WAIT = 60.seconds
        val OFFLINE_PAUSE = 3.seconds
        const val POLL = 500L
        val INVITE_CODE = Regex("[ABCDEFGHJKMNPQRSTUVWXYZ23456789]{10}")
        const val INVITE_HOURS = 72L
        const val SKEW_SECONDS = 60L

        // How scripts/clear-test-nappies.sh knows the nappy a stopped run left behind.
        const val NAPPY_PHOTO_NOTE = "Two-phone test: nappy photo"
        const val IMPORT_ID = "c5c5c5c5-0000-4000-8000-000000000001"
    }
}

private suspend fun Backend.familyOfEntry(id: String): String? =
    database.getOptional("SELECT family_id FROM entry WHERE id = ?", listOf(id)) { it.getString(0)!! }

/** Where this phone's entries and memories go: the test [family], its baby [child] and its parents' names. */
private suspend fun Backend.testContext(
    family: String,
    child: String,
): LogContext {
    val names =
        database
            .getAll("SELECT user_id, display_name FROM family_member WHERE family_id = ?", listOf(family)) {
                it.getString(0)!! to it.getString(1).orEmpty()
            }.toMap()
    return object : LogContext {
        override val authorId = userId()
        override val familyId = family
        override val childId = child
        override val hasOtherParent = true

        override fun nameOf(userId: String) = names[userId] ?: "Someone"
    }
}

private fun Backend.userId(): String = requireNotNull(client.auth.currentUserOrNull()).id

private suspend fun Backend.entryCount(id: String): Int =
    database.get("SELECT count(*) FROM entry WHERE id = ?", listOf(id)) { it.getLong(0)!!.toInt() }

private suspend fun Backend.childCount(): Int {
    val sql = "SELECT count(*) FROM child"
    return database.get(sql) { it.getLong(0)!!.toInt() }
}

private suspend fun Backend.childOf(family: String): String? =
    database.getOptional("SELECT id FROM child WHERE family_id = ?", listOf(family)) { it.getString(0)!! }

/** The family that A owns and B belongs to, setting it up the first time. */
private suspend fun testFamilyOf(
    phoneA: Backend,
    phoneB: Backend,
): String {
    val familyId =
        activeFamily(phoneA)
            ?: phoneA.client.postgrest
                .rpc(
                    "create_family",
                    buildJsonObject {
                        put("child_id", UUID.randomUUID().toString())
                        put("child_name", "Test baby")
                        put("birth_date", "2026-01-01")
                        put("display_name", "Parent A")
                    },
                ).decodeList<JsonObject>()
                .single()["family_id"]!!
                .jsonPrimitive.content
    when (activeFamily(phoneB)) {
        familyId -> {
            Unit
        }

        null -> {
            val code =
                phoneA.client.postgrest
                    .rpc("create_invitation", buildJsonObject { put("target_family", familyId) })
                    .decodeAs<String>()
            val answer =
                phoneB.client.postgrest
                    .rpc(
                        "accept_invitation",
                        buildJsonObject {
                            put("code", code)
                            put("display_name", "Parent B")
                        },
                    ).decodeList<JsonObject>()
                    .single()
            check(answer["refusal"] is JsonNull) { "Invitation refused: ${answer["refusal"]}" }
        }

        else -> {
            error("Test account B already belongs to another family")
        }
    }
    return familyId
}

private suspend fun activeFamily(phone: Backend): String? =
    phone.client
        .from("family_member")
        .select {
            filter {
                eq("user_id", phone.userId())
                eq("status", "active")
            }
        }.decodeList<JsonObject>()
        .firstOrNull()
        ?.get("family_id")
        ?.jsonPrimitive
        ?.content
