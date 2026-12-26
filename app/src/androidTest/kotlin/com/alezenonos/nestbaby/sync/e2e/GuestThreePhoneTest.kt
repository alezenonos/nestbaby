package com.alezenonos.nestbaby.sync.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.alezenonos.nestbaby.BuildConfig
import com.alezenonos.nestbaby.family.FamilyResult
import com.alezenonos.nestbaby.family.logContexts
import com.alezenonos.nestbaby.logbook.DatabaseEntryStore
import com.alezenonos.nestbaby.logbook.DatabaseMemoryStore
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.sync.BackendConfig
import com.alezenonos.nestbaby.sync.backend.Backend
import com.alezenonos.nestbaby.sync.backend.PowerSyncEntryTable
import com.alezenonos.nestbaby.sync.backend.PowerSyncMemoryTable
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

/**
 * The guest's journey from the guest accounts design, on three phones against the real backend and
 * sync service: the owner (A), the other parent (B) and a guest (C). All three run in this one test
 * process, each with its own sign-in and on-device database.
 *
 * Needs what [TwoPhoneSyncTest] needs, whose family it uses, and a third confirmed test account
 * that is in no family, passed as instrumentation arguments syncTestEmailC and syncTestPasswordC.
 * Each test invites C as a guest and C is out of the family again when it ends, so it can run every time.
 */
@RunWith(AndroidJUnit4::class)
class GuestThreePhoneTest {
    private val scope = CoroutineScope(SupervisorJob())
    private lateinit var phoneA: Backend
    private lateinit var phoneB: Backend
    private lateinit var phoneC: Backend
    private lateinit var familyId: String
    private lateinit var childId: String

    // What a test writes to the live test family, removed after the test even when it fails part-way.
    private val writtenEntries = mutableListOf<String>()
    private val writtenMemories = mutableListOf<String>()

    @Before
    fun signInTheThreePhones() =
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

            fun phone(letter: String) =
                Backend(context, config, "guest-test-phone-$letter.db", MemorySessionManager()).also { it.start(scope) }
            phoneA = phone("a")
            phoneB = phone("b")
            phoneC = phone("c")
            phoneA.signIn(arg("syncTestEmailA"), arg("syncTestPasswordA"))
            phoneB.signIn(arg("syncTestEmailB"), arg("syncTestPasswordB"))
            phoneC.signIn(arg("syncTestEmailC"), arg("syncTestPasswordC"))

            familyId = requireNotNull(phoneA.membership()?.text("family_id")) { "Test account A has no family yet" }
            assertEquals("B must be in A's family", familyId, phoneB.membership()?.text("family_id"))
            // A run that failed part-way can have left the guest in the family.
            if (phoneC.membership() != null) assertEquals(FamilyResult.DONE, phoneC.family.leaveFamily())
            childId = waitFor("the baby to reach phone B") { phoneB.childOf(familyId) }
            waitFor<String>("the baby to reach phone A") { phoneA.childOf(familyId) }
        }

    @After
    fun tearDown() =
        runBlocking<Unit> {
            try {
                // The guest's phone first: anything it still holds unsent must not upload after the clean-up.
                phoneC.database.disconnectAndClear()
                phoneA.family.cancelInvite(familyId)
                phoneA.family.removeMember(phoneC.userId())
                // A write a failed test left waiting on the owner's phone would upload in a later test,
                // when its id is forgotten: deleting it there and draining the queue sends the delete.
                writtenEntries.forEach { phoneA.database.execute("DELETE FROM entry WHERE id = ?", listOf(it)) }
                writtenMemories.forEach { phoneA.database.execute("DELETE FROM memory WHERE id = ?", listOf(it)) }
                phoneA.connect()
                waitFor("phone A to upload its clean-up") { phoneA.pendingCount().takeIf { it == 0 } }
                if (writtenEntries.isNotEmpty()) {
                    phoneA.client.postgrest
                        .from("entry")
                        .delete { filter { isIn("id", writtenEntries) } }
                }
                if (writtenMemories.isNotEmpty()) {
                    phoneA.client.postgrest
                        .from("memory")
                        .delete { filter { isIn("id", writtenMemories) } }
                }
            } finally {
                scope.cancel()
                listOf(phoneA, phoneB, phoneC).forEach { it.database.close() }
            }
        }

    @Test
    fun `C2_aGuestSeesTheLogWithoutNamesOrMemoriesAndLogsUnderTheirOwnName`() =
        runBlocking<Unit> {
            val byOwner = Entry.Vaccine(LocalDateTime.now().withNano(0), YOU, "Guest journey test")
            writtenEntries += byOwner.id
            phoneA.entryStore().add(byOwner)
            // Phone A's log is open by now: the entry store waited for it.
            val memories = DatabaseMemoryStore(PowerSyncMemoryTable(phoneA.database), phoneA.log(), scope)
            val memory = Memory("Guest journey test", LocalDate.now(), YOU, "Not for guests.")
            writtenMemories += memory.id
            memories.add(memory)
            waitFor<Int>("phone B to show the owner's memory") { phoneB.count("memory", memory.id).takeIf { it == 1 } }

            joinAsGuest()
            val guestId = phoneC.userId()
            val onC = waitFor("the guest's phone to show the family") { phoneC.familyView(guestId).first() }
            assertEquals(listOf(familyId, childId, true), listOf(onC.familyId, onC.childId, onC.isGuest))
            assertEquals("a guest's phone holds no member but themselves", listOf(guestId), phoneC.memberIds())

            // The whole log, without who logged it, and no memory.
            val storeC = phoneC.entryStore()
            val seen = waitFor("the guest's phone to show the owner's entry") { storeC.book.value.find(byOwner.id) }
            assertEquals("Family", seen.by)
            assertEquals("a guest's phone holds no memories", 0, phoneC.count("memory"))

            // Both parents see who the guest is and what the guest logs, under the guest's name.
            val guest =
                waitFor("phone B to show the guest") {
                    phoneB
                        .familyView(phoneB.userId())
                        .first()
                        ?.members
                        ?.firstOrNull { it.userId == guestId }
                }
            assertEquals(listOf("guest", "grandmother"), listOf(guest.role, guest.relationship))
            val byGuest = Entry.Vaccine(LocalDateTime.now().withNano(0), YOU, "Guest journey test 2")
            writtenEntries += byGuest.id
            storeC.add(byGuest)
            val storeB = phoneB.entryStore()
            val onB = waitFor("phone B to show the guest's entry") { storeB.book.value.find(byGuest.id) }
            assertEquals(guest.displayName, onB.by)

            waitFor<Int>("phone A to show the guest's entry") { phoneA.entryCount(byGuest.id).takeIf { it == 1 } }
            phoneA.entryStore().delete(byOwner.id)
            phoneA.entryStore().delete(byGuest.id)
            memories.delete(memory.id)
            waitFor("the deletes to reach phone B") {
                val entries = phoneB.entryCount(byOwner.id) + phoneB.entryCount(byGuest.id)
                Unit.takeIf { entries + phoneB.count("memory", memory.id) == 0 }
            }
        }

    @Test
    fun `C7_removingAGuestClearsTheirPhoneAndKeepsWhatTheyLogged`() =
        runBlocking<Unit> {
            joinAsGuest()
            val guestId = phoneC.userId()
            val byGuest = Entry.Vaccine(LocalDateTime.now().withNano(0), YOU, "Guest journey test")
            writtenEntries += byGuest.id
            phoneC.entryStore().add(byGuest)
            waitFor("phone A to show the guest's entry") { phoneA.entryCount(byGuest.id).takeIf { it == 1 } }
            assertTrue(phoneC.count("child") > 0)

            assertEquals(FamilyResult.DONE, phoneA.family.removeMember(guestId))
            waitFor("the guest's phone to lose the family") {
                Unit.takeIf { phoneC.count("child") + phoneC.count("entry") + phoneC.count("family_member") == 0 }
            }
            assertEquals("the server no longer counts the guest as a member", null, phoneC.membership())
            assertEquals("the family keeps what the guest logged", 1, phoneA.entryCount(byGuest.id))

            phoneA.database.execute("DELETE FROM entry WHERE id = ?", listOf(byGuest.id))
            waitFor<Int>("the delete to reach phone B") { phoneB.entryCount(byGuest.id).takeIf { it == 0 } }
        }

    @Test
    fun `C4_anEntryTheGuestsPhoneHadNotSentStillArrivesAfterTheyAreRemoved`() =
        runBlocking<Unit> {
            joinAsGuest()
            val guestId = phoneC.userId()
            waitFor("the guest's phone to show the family") { phoneC.familyView(guestId).first() }
            // The server takes a late entry only when it happened while its author was a member, by the
            // server's own clock: a second after joining, and the removal comes later than that.
            val joined = OffsetDateTime.parse(requireNotNull(phoneC.membership()?.text("joined_at")))
            val id = UUID.randomUUID().toString().also { writtenEntries += it }
            phoneC.disconnect()
            phoneC.database.execute(
                "INSERT INTO entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id) " +
                    "VALUES (?, ?, ?, 'bottle', ?, 'Etc/UTC', ?, ?)",
                listOf(id, familyId, childId, joined.plusSeconds(1).toInstant().toString(), BOTTLE, guestId),
            )
            delay(OFFLINE_PAUSE)
            assertEquals(FamilyResult.DONE, phoneA.family.removeMember(guestId))
            assertEquals("phone A must not have it while the guest is offline", 0, phoneA.entryCount(id))

            phoneC.connect()
            waitFor("phone A to show the removed guest's entry") { phoneA.entryCount(id).takeIf { it == 1 } }
            assertEquals(guestId, phoneA.authorOf(id))
            waitFor("the guest's phone to finish uploading") { phoneC.pendingCount().takeIf { it == 0 } }

            phoneA.database.execute("DELETE FROM entry WHERE id = ?", listOf(id))
            waitFor<Int>("the delete to reach phone B") { phoneB.entryCount(id).takeIf { it == 0 } }
        }

    /** The owner invites a grandmother and C joins with the code, as the app's screens do. */
    private suspend fun joinAsGuest() {
        val invite = phoneA.family.createInvitation(familyId, guest = true, relationship = "grandmother")
        assertEquals(FamilyResult.DONE, invite.result)
        assertEquals(FamilyResult.DONE, phoneC.family.join(requireNotNull(invite.value)))
    }

    private val stores = mutableMapOf<Backend, DatabaseEntryStore>()

    /** This phone's entries as the app shows them: where they go and whose name they carry is the app's rule. */
    private suspend fun Backend.entryStore(): DatabaseEntryStore {
        stores[this]?.let { return it }
        // A write made before the phone knows its family would only be kept for later.
        waitFor("a phone's log to open") { log().value?.takeIf { it.childId == childId } }
        return DatabaseEntryStore(PowerSyncEntryTable(database), log(), scope).also { stores[this] = it }
    }

    private val logs = mutableMapOf<Backend, StateFlow<LogContext?>>()

    /** Where this phone's entries and memories go, as the app works it out. */
    private fun Backend.log(): StateFlow<LogContext?> =
        logs.getOrPut(this) { logContexts(authState, this::familyView).stateIn(scope, SharingStarted.Eagerly, null) }

    private fun Backend.userId(): String = requireNotNull(client.auth.currentUserOrNull()).id

    /** This account's active membership as the server answers it, or none. */
    private suspend fun Backend.membership(): JsonObject? =
        client
            .from("family_member")
            .select {
                filter {
                    eq("user_id", userId())
                    eq("status", "active")
                }
            }.decodeList<JsonObject>()
            .firstOrNull()

    private fun JsonObject.text(key: String): String = getValue(key).jsonPrimitive.content

    /** How many rows of [table] this phone holds: all of them, or the one with [id]. */
    private suspend fun Backend.count(
        table: String,
        id: String? = null,
    ): Int {
        val sql = "SELECT count(*) FROM $table WHERE ? IS NULL OR id = ?"
        return database.get(sql, listOf(id, id)) { it.getLong(0)!!.toInt() }
    }

    private suspend fun Backend.entryCount(id: String): Int =
        database.get("SELECT count(*) FROM entry WHERE id = ?", listOf(id)) { it.getLong(0)!!.toInt() }

    private suspend fun Backend.authorOf(id: String): String? =
        database.getOptional("SELECT author_id FROM entry WHERE id = ?", listOf(id)) { it.getString(0)!! }

    private suspend fun Backend.memberIds(): List<String> {
        val sql = "SELECT user_id FROM family_member"
        return database.getAll(sql) { it.getString(0)!! }
    }

    private suspend fun Backend.childOf(family: String): String? =
        database.getOptional("SELECT id FROM child WHERE family_id = ?", listOf(family)) { it.getString(0)!! }

    private suspend fun <T : Any> waitFor(
        what: String,
        check: suspend () -> T?,
    ): T =
        try {
            withTimeout(SYNC_WAIT) {
                var result = check()
                while (result == null) {
                    delay(POLL)
                    result = check()
                }
                result
            }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            val states = listOf(phoneA, phoneB, phoneC).map { it.database.currentStatus }
            throw AssertionError("Timed out waiting for $what. A, B, C: $states", e)
        }

    private companion object {
        val SYNC_WAIT = 60.seconds
        val OFFLINE_PAUSE = 3.seconds
        const val POLL = 500L
        const val BOTTLE = """{"amount_ml":120}"""
    }
}
