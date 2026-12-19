package com.alezenonos.nestbaby.sync.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.alezenonos.nestbaby.BuildConfig
import com.alezenonos.nestbaby.sync.BackendConfig
import com.alezenonos.nestbaby.sync.RejectedChange
import com.alezenonos.nestbaby.sync.SignOutGuard
import com.alezenonos.nestbaby.sync.backend.Backend
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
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
 * Account A owns the test family; B is added to it the first time the test runs.
 */
@RunWith(AndroidJUnit4::class)
class TwoPhoneSyncTest {
    private val scope = CoroutineScope(SupervisorJob())
    private lateinit var phoneA: Backend
    private lateinit var phoneB: Backend
    private lateinit var familyId: String
    private lateinit var childId: String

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
            joinTestFamily()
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
            scope.cancel()
            phoneA.database.close()
            phoneB.database.close()
        }

    @Test
    fun `C4_anEntryLoggedOfflineReachesTheOtherPhone`() =
        runBlocking<Unit> {
            val id = UUID.randomUUID().toString()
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
            val id = UUID.randomUUID().toString()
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
            val id = UUID.randomUUID().toString()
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
    fun `C7_signingOutClearsThePhonesCopy`() =
        runBlocking<Unit> {
            assertTrue(phoneA.childCount() > 0)
            SignOutGuard(phoneA, phoneA).signOut(discardPending = true)
            waitFor<Int>("phone A's copy to be cleared") { phoneA.childCount().takeIf { it == 0 } }
        }

    private suspend fun Backend.logBottle(id: String) {
        database.execute(
            "INSERT INTO entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id) " +
                "VALUES (?, ?, ?, 'bottle', ?, 'Europe/Nicosia', ?, ?)",
            listOf(id, familyId, childId, Instant.now().toString(), """{"amount_ml":120}""", userId()),
        )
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

    /** Makes sure A owns a family and B belongs to it, setting them up the first time. */
    private suspend fun joinTestFamily() {
        familyId = activeFamily(phoneA)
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
    }
}
