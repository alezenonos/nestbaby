package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.sync.DailyLimit
import com.alezenonos.nestbaby.sync.RejectedChange
import com.alezenonos.nestbaby.sync.RejectedChanges
import com.powersync.PowerSyncDatabase
import com.powersync.db.ThrowableTransactionCallback
import com.powersync.db.crud.CrudEntry
import com.powersync.db.crud.CrudRow
import com.powersync.db.crud.CrudTransaction
import com.powersync.db.crud.UpdateType
import com.powersync.db.internal.PowerSyncTransaction
import com.powersync.db.schema.Table
import com.powersync.db.schema.TrackPreviousValuesOptions
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.IOException
import java.lang.reflect.Proxy
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import kotlin.concurrent.thread

/**
 * What happens to a queued change when the server refuses it. The auth library forgets the session while the app is
 * in the background, so an upload still running then is sent as nobody: the server answers 401 with the access
 * rules' code, 42501. A signed-in parent it refuses gets 403 with the same code.
 */
class ReportingUploaderTest {
    private val rejected = RejectedChanges()
    private val reached = MutableStateFlow<DailyLimit?>(null)
    private var finished = 0
    private val removed = mutableListOf<String>()

    /** At each pause, the limit reached and how many uploads had finished. */
    private val whilePaused = mutableListOf<Pair<DailyLimit?, Int>>()

    @Test
    fun `C4 a change sent without a session stays in the queue, whatever it is`() {
        for (op in listOf(UpdateType.PUT, UpdateType.PATCH, UpdateType.DELETE)) {
            assertEquals(401, statusOf { upload("photo", op, status = 401) })
        }
        assertEquals(0, finished)
        assertEquals(emptyList<RejectedChange>(), rejected.events.replayCache)
    }

    @Test
    fun `C4 an import sent without a session stays in the queue`() {
        assertEquals(401, statusOf { upload("import_batch", UpdateType.PUT, status = 401) })
        assertEquals(0, finished)
        assertEquals(emptyList<RejectedChange>(), rejected.events.replayCache)
    }

    @Test
    fun `C4 a change a signed-in parent may not make is dropped, and that is said`() {
        upload("entry", UpdateType.PUT, status = 403)
        upload("import_batch", UpdateType.PUT, status = 403)
        assertEquals(2, finished)
        val expected = listOf(RejectedChange("entry", "row", "42501"), RejectedChange("import_batch", "row", "42501"))
        assertEquals(expected, rejected.events.replayCache)
    }

    // Daily entry limit design, 2026-12-25: an entry over the limit is never dropped.
    @Test
    fun `C4 an entry over the daily limit stays queued, is asked about again, and says so until it is taken`() {
        val sent = uploadAll(listOf(put("entry", "a")), Answer.FULL, Answer.FULL, Answer.TAKEN)
        assertEquals(listOf(listOf("a"), listOf("a"), listOf("a")), sent)
        assertEquals(listOf<Pair<DailyLimit?, Int>>(DailyLimit.LOGGED to 0, DailyLimit.LOGGED to 0), whilePaused)
        assertEquals(1, finished)
        assertNull(reached.value)
        assertEquals(emptyList<RejectedChange>(), rejected.events.replayCache)
    }

    @Test
    fun `C4 an import over its daily limit carries on with the records that were refused`() {
        val changes = listOf(put("import_batch", "i"), put("entry", "a", "i"), put("entry", "b", "i"))
        val sent = uploadAll(changes, Answer.TAKEN, Answer.FULL, Answer.TAKEN)
        assertEquals(listOf(listOf("i"), listOf("a", "b"), listOf("a", "b")), sent)
        assertEquals(listOf<Pair<DailyLimit?, Int>>(DailyLimit.IMPORTED to 0), whilePaused)
        assertEquals(1, finished)
        assertNull(reached.value)
        assertEquals(emptyList<RejectedChange>(), rejected.events.replayCache)
    }

    @Test
    fun `an entry refused for good while it waits no longer says the limit was reached`() {
        uploadAll(listOf(put("entry", "a")), Answer.FULL, Answer(409, "23503"))
        assertEquals(listOf(RejectedChange("entry", "a", "23503")), rejected.events.replayCache)
        assertNull(reached.value)
    }

    // Issue 186: both parents edit one bottle while offline; the second upload put back the first one's amount.
    @Test
    fun `C4 an edit leaves what the other parent changed on the server meanwhile`() {
        val sent =
            edit(
                before = """{"ml":120,"milk":"formula"}""",
                after = """{"ml":120,"milk":"formula","note":"slept after"}""",
                Answer(200, body = stored("""{"ml":90,"milk":"formula"}""", "10:00:00.123456")),
                Answer(200, body = WRITTEN),
            )
        assertEquals(listOf("GET", "PATCH"), sent.map { it.method })
        assertEquals("""{"ml":90,"milk":"formula","note":"slept after"}""".json(), sent.last().details())
        // Written only over the version it was merged with.
        assertTrue("updated_at=eq.2026-12-26T10:00:00.123456+00:00" in sent.last().query, sent.last().query)
        assertTrue("id=eq.row" in sent.last().query, sent.last().query)
        assertEquals(1, finished)
    }

    @Test
    fun `C4 an edit is merged again when the other parent's arrives in between`() {
        val sent =
            edit(
                before = """{"ml":120,"milk":"formula"}""",
                after = """{"ml":120,"milk":"formula","note":"slept after"}""",
                Answer(200, body = stored("""{"ml":120,"milk":"formula"}""", "10:00:00")),
                Answer(200, body = "[]"),
                Answer(200, body = stored("""{"ml":90,"milk":"formula"}""", "10:00:01")),
                Answer(200, body = WRITTEN),
            )
        assertEquals(listOf("GET", "PATCH", "GET", "PATCH"), sent.map { it.method })
        assertEquals("""{"ml":90,"milk":"formula","note":"slept after"}""".json(), sent.last().details())
        assertEquals(1, finished)
    }

    // Issue 188: both parents switched one feed while apart, and a second side was left running.
    @Test
    fun `C4 a switch the other parent made first is not made again`() {
        val sent = switch(here = RUNNING, Answer(200, body = ENDED), Answer(200, body = """[{"details":$RUNNING}]"""))
        assertEquals(listOf("GET", "GET"), sent.map { it.method })
        // Theirs is the side that began the moment they ended the one before it.
        val asked = sent.last().query
        for (part in listOf("occurred_at=eq.2026-12-26T10:03:00+00:00", "child_id=eq.baby", "type=eq.breastfeed")) {
            assertTrue(part in asked, asked)
        }
        assertTrue("id=neq.next" in asked, asked)
        assertEquals(1, finished)
        // It leaves this phone too, so it cannot be stopped later: that would change a row the server never got.
        assertEquals(listOf("next"), removed)
        assertEquals(emptyList<RejectedChange>(), rejected.events.replayCache)
    }

    @Test
    fun `C4 a side switched to is kept when no other is running`() {
        val saved = arrayOf(Answer(200, body = STORED), Answer(200, body = WRITTEN), Answer.TAKEN)
        val upload = listOf("GET", "PATCH", "POST")
        // The other parent stopped the feed, or has already stopped the side they switched to.
        for (others in listOf("[]", """[{"details":{"side":"right","minutes":12}}]""")) {
            val sent = switch(here = RUNNING, Answer(200, body = ENDED), Answer(200, body = others), *saved)
            assertEquals(listOf("GET", "GET") + upload, sent.map { it.method })
        }
        // Nobody else touched the feed.
        val alone = switch(here = RUNNING, Answer(200, body = STILL_RUNNING), *saved)
        assertEquals(listOf("GET") + upload, alone.map { it.method })
        assertEquals(3, finished)
    }

    // Once stopped it is a finished feed: never lost, even beside another, and even when it is stopped while the
    // server is being asked.
    @Test
    fun `C4 a side switched to and stopped is kept, however late it is stopped`() {
        val saved = arrayOf(Answer(200, body = STORED), Answer(200, body = WRITTEN), Answer.TAKEN)
        val others = Answer(200, body = """[{"details":$RUNNING}]""")
        for (asked in 0..2) {
            val sent = switch(here = RUNNING, Answer(200, body = ENDED), others, *saved, stoppedAfter = asked)
            assertEquals(listOf("GET", "GET", "GET", "PATCH", "POST"), sent.map { it.method })
        }
        assertEquals(emptyList<String>(), removed)
    }

    // An access rule that forbids the edit writes no row and says nothing; asking for ever would block the queue.
    @Test
    fun `an edit this person may not make does not hold up the queue`() {
        val row = stored("""{"ml":90,"milk":"formula"}""", "10:00:00")
        val sent =
            edit(
                before = """{"ml":120}""",
                after = """{"ml":100}""",
                Answer(200, body = row),
                Answer(200, body = "[]"),
                Answer(200, body = row),
                Answer(204),
            )
        assertEquals(4, sent.size)
        assertEquals(1, finished)
    }

    // The server shows no rows to a request without a session, just as for a deleted entry.
    @Test
    fun `C4 an edit sent without a session stays in the queue though no row is shown`() {
        val status =
            statusOf { edit("""{"ml":120}""", """{"ml":100}""", Answer(200, body = "[]"), Answer(401, "42501")) }
        assertEquals(401, status)
        assertEquals(0, finished)
        assertEquals(emptyList<RejectedChange>(), rejected.events.replayCache)
    }

    @Test
    fun `an edit of the time alone is sent as it is`() {
        val change = """{"op":"PATCH","type":"entry","id":"row","data":{"occurred_at":"2026-12-26T10:00:00Z"}}"""
        val sent = send(CrudEntry.fromRow(CrudRow("1", change, 1)), Answer(204))
        assertEquals(listOf("PATCH"), sent.map { it.method })
        assertEquals("""{"occurred_at":"2026-12-26T10:00:00Z"}""", sent.single().body)
    }

    @Test
    fun `the phone queues an entry's details with what they were`() {
        val tables = localSchema.tables.filterIsInstance<Table>()
        val tracked = tables.associate { it.name to it.options.trackPreviousValues }
        val details = TrackPreviousValuesOptions(columnFilter = listOf("details"), onlyWhenChanged = true)
        assertEquals(mapOf("entry" to details), tracked.filterValues { it != null })
    }

    /** What the server shows of the row, last changed on 26 December at [time]. */
    private fun stored(
        details: String,
        time: String,
    ) = """[{"details":$details,"updated_at":"2026-12-26T$time+00:00"}]"""

    /** Uploads one edit of an entry's details, as the phone queues it; the requests it made. */
    private fun edit(
        before: String,
        after: String,
        vararg answers: Answer,
    ): List<Request> {
        val (old, new) = listOf(before, after).map { JsonPrimitive(it).toString() }
        val change = """{"op":"PATCH","type":"entry","id":"row","data":{"details":$new},"old":{"details":$old}}"""
        return send(CrudEntry.fromRow(CrudRow("1", change, 1)), *answers)
    }

    /**
     * Uploads a switch from a left side to the side `next`, which is as [here] on the phone until it is stopped after
     * [stoppedAfter] requests; the requests.
     */
    private fun switch(
        here: String,
        vararg answers: Answer,
        stoppedAfter: Int = Int.MAX_VALUE,
    ): List<Request> {
        val (old, new) = listOf(RUNNING, """{"side":"left","minutes":5}""").map { JsonPrimitive(it).toString() }
        val end = """{"op":"PATCH","type":"entry","id":"row","data":{"details":$new},"old":{"details":$old}}"""
        val side = """"type":"breastfeed","child_id":"baby","details":${JsonPrimitive(RUNNING)}"""
        val next = """{"op":"PUT","type":"entry","id":"next","data":{$side}}"""
        val changes = listOf(end, next).map { CrudEntry.fromRow(CrudRow("1", it, 1)) }
        val details = { asked: Int -> if (asked < stoppedAfter) here else STOPPED }
        return send(changes, answers.toList(), details)
    }

    /** Uploads [change] to a server that gives [answers] in turn; the requests it made. */
    private fun send(
        change: CrudEntry,
        vararg answers: Answer,
    ) = send(listOf(change), answers.toList()) { null }

    private fun send(
        changes: List<CrudEntry>,
        answers: List<Answer>,
        here: (Int) -> String?,
    ): List<Request> {
        val sent = mutableListOf<Request>()
        val left = ArrayDeque(answers)
        val answer = { request: Request ->
            sent += request
            left.removeFirst()
        }
        val phone = databaseWith(CrudTransaction(1, changes) { finished++ }) { here(sent.size) }
        serving(answer) { it.uploadMutations(phone) }
        assertEquals(emptyList<Answer>(), left.toList())
        return sent
    }

    private fun String.json() = Json.parseToJsonElement(this)

    private fun Request.details() = body.json().jsonObject["details"]

    private fun put(
        table: String,
        id: String,
        import: String? = null,
    ): CrudEntry {
        val data = import?.let { """{"import_id":"$it"}""" } ?: "{}"
        return CrudEntry.fromRow(CrudRow("1", """{"op":"PUT","type":"$table","id":"$id","data":$data}""", 1))
    }

    /** Uploads [changes], queued together, to a server that gives [answers] in turn; the ids in each request. */
    private fun uploadAll(
        changes: List<CrudEntry>,
        vararg answers: Answer,
    ): List<List<String>> {
        val sent = mutableListOf<List<String>>()
        val left = ArrayDeque(answers.toList())
        val answer = { request: Request ->
            sent += Regex(""""id":"(\w+)"""").findAll(request.body).map { it.groupValues[1] }.toList()
            left.removeFirst()
        }
        serving(answer) { it.uploadMutations(databaseWith(CrudTransaction(1, changes) { finished++ })) }
        return sent
    }

    /** The server's answer that [upload] failed with, which makes the sync library try it again later. */
    private fun statusOf(upload: () -> Unit): Int? {
        val causes = generateSequence<Throwable>(assertThrows<Exception> { upload() }) { it.cause }
        return causes.filterIsInstance<PostgrestRestException>().firstOrNull()?.statusCode
    }

    /** Uploads one queued change to a server that answers everything with [status] and the access rules' code. */
    private fun upload(
        table: String,
        op: UpdateType,
        status: Int,
    ) = serving({ Answer(status, "42501") }) { uploader ->
        val change = CrudEntry.fromRow(CrudRow("1", """{"op":"$op","type":"$table","id":"row","data":{}}""", 1))
        uploader.uploadMutations(databaseWith(CrudTransaction(1, listOf(change)) { finished++ }))
    }

    /** Runs [upload] against a server that gives each request to [answer]. */
    private fun serving(
        answer: (Request) -> Answer,
        upload: suspend (ReportingUploader) -> Unit,
    ) = ServerSocket(0).use { server ->
        thread(isDaemon = true) {
            try {
                while (true) server.accept().use { it.reply(answer) }
            } catch (_: IOException) {
                // Closed: the upload is over.
            }
        }
        val client = createSupabaseClient("http://127.0.0.1:${server.localPort}", "key") { install(Postgrest) }
        val uploader = ReportingUploader(client, rejected, reached) { whilePaused += reached.value to finished }
        runBlocking { upload(uploader) }
    }

    /** A request as the server reads it, its [query] decoded. */
    private data class Request(
        val method: String,
        val query: String,
        val body: String,
    )

    /** An HTTP [status], the database's [code] when it refuses, and otherwise the rows in [body]. */
    private data class Answer(
        val status: Int,
        val code: String? = null,
        val body: String = "",
    ) {
        companion object {
            val TAKEN = Answer(201)
            val FULL = Answer(429, "PT429")
        }
    }

    private fun Socket.reply(answer: (Request) -> Answer) {
        val request = getInputStream().bufferedReader()
        val head = generateSequence { request.readLine()?.ifEmpty { null } }.toList()
        val length = head.firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }?.substringAfter(":")
        val sent = CharArray(length?.trim()?.toInt() ?: 0) { request.read().toChar() }.concatToString()
        val (method, address) = head.first().split(" ")
        val query = URLDecoder.decode(address.substringAfter("?", ""), Charsets.UTF_8)
        val (status, code, rows) = answer(Request(method, query, sent))
        val body = code?.let { """{"code":"$it","details":null,"hint":null,"message":"refused"}""" } ?: rows
        val reply =
            listOf(
                "HTTP/1.1 $status Answer",
                "Content-Type: application/json",
                "Content-Length: ${body.length}",
                "Connection: close",
                "",
                body,
            ).joinToString("\r\n")
        getOutputStream().write(reply.toByteArray())
    }

    /** A database of which only the upload [queue] is used, and the details of an entry, [here]. */
    private fun databaseWith(
        queue: CrudTransaction,
        here: () -> String? = { null },
    ): PowerSyncDatabase {
        val inside =
            fake<PowerSyncTransaction> { method, args ->
                when (method) {
                    "getOptional" -> here()
                    "execute" -> 1L.also { removed += (args[1] as List<*>).single().toString() }
                    else -> error("not used: $method")
                }
            }
        return fake { method, args ->
            when (method) {
                "getNextCrudTransaction" -> queue
                "writeTransaction" -> (args[0] as ThrowableTransactionCallback<*>).execute(inside)
                else -> error("not used: $method")
            }
        }
    }

    private inline fun <reified T> fake(crossinline answer: (String, List<Any?>) -> Any?): T =
        Proxy.newProxyInstance(javaClass.classLoader, arrayOf(T::class.java)) { _, method, args ->
            answer(method.name, args.orEmpty().toList())
        } as T

    private companion object {
        /** What the server answers to an edit that found its row. */
        const val WRITTEN = """[{"id":"row"}]"""

        /** A side being timed, and what the server shows of the one before it: ended by the other parent, or not. */
        const val RUNNING = """{"side":"left"}"""
        const val STOPPED = """{"side":"left","minutes":5}"""
        const val ENDED = """[{"details":{"side":"left","minutes":3},"ended_at":"2026-12-26T10:03:00+00:00"}]"""
        const val STILL_RUNNING = """[{"details":$RUNNING,"ended_at":null}]"""
        const val STORED = """[{"details":$RUNNING,"updated_at":"2026-12-26T10:00:00+00:00"}]"""
    }
}
