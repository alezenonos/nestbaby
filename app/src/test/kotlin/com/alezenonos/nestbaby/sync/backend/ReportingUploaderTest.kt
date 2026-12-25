package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.sync.DailyLimit
import com.alezenonos.nestbaby.sync.RejectedChange
import com.alezenonos.nestbaby.sync.RejectedChanges
import com.powersync.PowerSyncDatabase
import com.powersync.db.crud.CrudEntry
import com.powersync.db.crud.CrudRow
import com.powersync.db.crud.CrudTransaction
import com.powersync.db.crud.UpdateType
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.IOException
import java.lang.reflect.Proxy
import java.net.ServerSocket
import java.net.Socket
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
        val answer = { body: String ->
            sent += Regex(""""id":"(\w+)"""").findAll(body).map { it.groupValues[1] }.toList()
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

    /** Runs [upload] against a server that gives each request's body to [answer]. */
    private fun serving(
        answer: (String) -> Answer,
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

    /** An HTTP [status], and the database's [code] when it refuses. */
    private data class Answer(
        val status: Int,
        val code: String? = null,
    ) {
        companion object {
            val TAKEN = Answer(201)
            val FULL = Answer(429, "PT429")
        }
    }

    private fun Socket.reply(answer: (String) -> Answer) {
        val request = getInputStream().bufferedReader()
        val head = generateSequence { request.readLine()?.ifEmpty { null } }.toList()
        val length = head.firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }?.substringAfter(":")
        val sent = CharArray(length?.trim()?.toInt() ?: 0) { request.read().toChar() }.concatToString()
        val (status, code) = answer(sent)
        val body = code?.let { """{"code":"$it","details":null,"hint":null,"message":"refused"}""" }.orEmpty()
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

    /** A database of which only the upload queue is used. */
    private fun databaseWith(queue: CrudTransaction) =
        Proxy.newProxyInstance(javaClass.classLoader, arrayOf(PowerSyncDatabase::class.java)) { _, method, _ ->
            check(method.name == "getNextCrudTransaction") { "not used: ${method.name}" }
            queue
        } as PowerSyncDatabase
}
