package com.alezenonos.nestbaby.update

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.alezenonos.nestbaby.NestBabyApplication
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.Milk
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.photos.PhotoStore
import com.alezenonos.nestbaby.photos.SavedPhoto
import com.alezenonos.nestbaby.sync.AuthState
import com.alezenonos.nestbaby.sync.backend.Backend
import com.alezenonos.nestbaby.ui.Flows
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * An update keeps what the phone holds: entries, a memory's photo, and changes made offline that have not
 * reached the server yet: a new entry, and a correction to one the server already has.
 *
 * Two halves, run by `scripts/update-test.sh` on one emulator, never by the ordinary test runs:
 * [seedBeforeTheUpdate] runs in the PREVIOUS version, through the app's own objects, and leaves the phone
 * offline; the script then installs the new version over it, as an update does, and runs
 * [C4_anUpdateKeepsEntriesPhotosAndUnsentChanges] in the new one.
 *
 * Needs the backend settings and test account A (instrumentation arguments syncTestEmailA,
 * syncTestPasswordA), and updateRunId, the same in both halves, from which the test's ids are made.
 */
@RunWith(AndroidJUnit4::class)
class UpdateKeepsDataTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as NestBabyApplication
    private val args = InstrumentationRegistry.getArguments()

    private fun arg(name: String) = requireNotNull(args.getString(name)) { "Missing instrumentation argument $name" }

    private val run by lazy { arg("updateRunId") }

    private fun idFor(what: String) = UUID.nameUUIDFromBytes("$run-$what".toByteArray()).toString()

    private val onlineEntry by lazy { idFor("online") }
    private val offlineEntry by lazy { idFor("offline") }
    private val memoryId by lazy { idFor("memory") }

    // Written by the first half in the app's own folder, which an update keeps, for the second half to compare.
    private val record get() = File(app.filesDir, "update-test-$run")

    private val backend: Backend get() = requireNotNull(app.backend) { "Backend settings are missing from the build" }
    private val flows: Flows get() = requireNotNull(app.flows) { "Backend settings are missing from the build" }
    private val photos: PhotoStore get() = requireNotNull(flows.logging.photos) { "This build keeps no photos" }

    @Test
    fun seedBeforeTheUpdate() =
        runBlocking<Unit> {
            network(on = true)
            // Made on first use: made now, the stores follow the sign-in below from its start.
            flows.logging.store
            backend.signIn(arg("syncTestEmailA"), arg("syncTestPasswordA"))
            familyReady()

            val first = bottle(onlineEntry, 90)
            flows.logging.store.add(first)
            waitFor("the first entry to be saved") { rowCount("entry", onlineEntry).takeIf { it == 1 } }
            requireNotNull(flows.logging.memories).add(Memory("Update test", LocalDate.now(), YOU, id = memoryId))
            waitFor("the memory to be saved") { rowCount("memory", memoryId).takeIf { it == 1 } }
            val problem = photos.addSaved(SavedPhoto(memoryId, "update-test.jpg", testPicture().toString()))
            assertEquals("adding the photo", null, problem)
            val photo = waitFor("the photo to be on the phone") { photos.photos.value[memoryId]?.singleOrNull() }
            val full = waitFor("the photo's full copy") { photos.picture(photo.id, PhotoSize.FULL) }
            waitFor("everything so far to reach the server", 90.seconds) {
                backend.pendingCount().takeIf { it == 0 }
            }

            network(on = false)
            delay(3.seconds)
            flows.logging.store.add(bottle(offlineEntry, 120))
            waitFor("the offline entry to be saved") { rowCount("entry", offlineEntry).takeIf { it == 1 } }
            flows.logging.store.update(first.copy(millilitres = 95), YOU, original = first)
            waitFor("the offline correction to be saved") { millilitres(onlineEntry).takeIf { it == "95" } }
            assertTrue("the offline entry and correction wait to be sent", backend.pendingCount() >= 2)

            record.writeText("${photo.id}\n${sha256(full)}\n")
        }

    @Test
    fun `C4_anUpdateKeepsEntriesPhotosAndUnsentChanges`() =
        runBlocking<Unit> {
            val (photoId, fullHash) = record.readLines()
            flows.logging.store
            try {
                // Still offline: what is checked here is what the update kept on the phone.
                val state = waitFor("the saved sign-in to load") { backend.authState.first { it != AuthState.Unknown } }
                assertTrue("still signed in after the update", state is AuthState.SignedIn)
                assertEquals("the entry sent before the update, corrected offline", "95", millilitres(onlineEntry))
                assertEquals("the entry logged offline", 1, rowCount("entry", offlineEntry))
                assertEquals("the memory", 1, rowCount("memory", memoryId))
                assertTrue("the offline changes still wait to be sent", backend.pendingCount() >= 2)
                val photo = waitFor("the photo on its memory") { photos.photos.value[memoryId]?.singleOrNull() }
                assertEquals("the same photo", photoId, photo.id)
                val full = photos.picture(photo.id, PhotoSize.FULL)
                assertEquals("the photo opens, unchanged", fullHash, full?.let(::sha256))

                network(on = true)
                waitFor("the offline changes to be sent", 120.seconds) {
                    backend.pendingCount().takeIf { it == 0 }
                }
                // An empty queue is not proof: a change the server refused leaves it too. Ask the server.
                assertEquals("the offline correction, on the server", listOf("95"), onServer(onlineEntry))
                assertEquals("the entry logged offline, on the server", listOf("120"), onServer(offlineEntry))
            } finally {
                cleanUp()
            }
        }

    // Leaves nothing in the live test family, even when the check fails part-way.
    private suspend fun cleanUp() {
        network(on = true)
        familyReady()
        flows.logging.store.delete(onlineEntry)
        flows.logging.store.delete(offlineEntry)
        flows.logging.memories?.delete(memoryId)
        withTimeoutOrNull(120.seconds) {
            while (backend.pendingCount() > 0) delay(1.seconds)
        }
        record.delete()
    }

    /** The bottle amounts the server holds for [id]: one, once the entry has arrived. */
    private suspend fun onServer(id: String): List<String> =
        backend.client
            .from("entry")
            .select { filter { eq("id", id) } }
            .decodeList<JsonObject>()
            .map { row ->
                row
                    .getValue("details")
                    .jsonObject
                    .getValue("ml")
                    .jsonPrimitive.content
            }

    private fun bottle(
        id: String,
        millilitres: Int,
    ) = Entry.Bottle(LocalDateTime.now(), YOU, millilitres, Milk.FORMULA, id = id)

    /** A small picture in the app's own cache, where the photo reader can open it like one picked. */
    private fun testPicture(): Uri {
        val file = File(app.cacheDir, "update-test.jpg")
        val bitmap = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(200, 120, 40)) }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return Uri.fromFile(file)
    }

    private fun network(on: Boolean) {
        val verb = if (on) "enable" else "disable"
        listOf("svc wifi $verb", "svc data $verb").forEach { command ->
            instrumentation.uiAutomation.executeShellCommand(command).close()
        }
    }

    /**
     * Waits until the app knows the signed-in parent's family. Until then the app's stores ignore
     * changes, as they do for anyone signed out, so a change made sooner would be lost.
     */
    private suspend fun familyReady() {
        val state = waitFor("the sign-in") { backend.authState.first { it != AuthState.Unknown } }
        val userId = (state as? AuthState.SignedIn)?.userId ?: error("Not signed in")
        waitFor("the family to arrive", 60.seconds) { backend.familyView(userId).first() }
        // The stores follow the same family through their own collectors: give those a moment.
        delay(2.seconds)
    }

    /** The bottle amount the phone holds for [id]. */
    private suspend fun millilitres(id: String): String {
        val sql = "SELECT CAST(json_extract(details, '\$.ml') AS TEXT) FROM entry WHERE id = ?"
        return backend.database.get(sql, listOf(id)) { it.getString(0).orEmpty() }
    }

    private suspend fun rowCount(
        table: String,
        id: String,
    ): Int = count("SELECT count(*) FROM $table WHERE id = ?", listOf(id))

    private suspend fun count(
        sql: String,
        parameters: List<Any?>,
    ): Int = backend.database.get(sql, parameters) { it.getLong(0)?.toInt() ?: 0 }

    private fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private suspend fun <T : Any> waitFor(
        what: String,
        timeout: Duration = 30.seconds,
        check: suspend () -> T?,
    ): T =
        withTimeoutOrNull(timeout) {
            var found: T? = check()
            while (found == null) {
                delay(500)
                found = check()
            }
            found
        } ?: error("Timed out waiting for $what")
}
