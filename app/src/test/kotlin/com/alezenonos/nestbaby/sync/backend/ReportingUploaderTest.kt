package com.alezenonos.nestbaby.sync.backend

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
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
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
    private var finished = 0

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
    ) = ServerSocket(0).use { server ->
        thread(isDaemon = true) {
            try {
                while (true) server.accept().use { it.refuse(status) }
            } catch (_: IOException) {
                // Closed: the upload is over.
            }
        }
        val client = createSupabaseClient("http://127.0.0.1:${server.localPort}", "key") { install(Postgrest) }
        val change = CrudEntry.fromRow(CrudRow("1", """{"op":"$op","type":"$table","id":"row","data":{}}""", 1))
        val queue = CrudTransaction(1, listOf(change)) { finished++ }
        runBlocking { ReportingUploader(client, rejected).uploadMutations(databaseWith(queue)) }
    }

    private fun Socket.refuse(status: Int) {
        val request = getInputStream().bufferedReader()
        val head = generateSequence { request.readLine()?.ifEmpty { null } }.toList()
        val length = head.firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }?.substringAfter(":")
        repeat(length?.trim()?.toInt() ?: 0) { request.read() }
        val body = """{"code":"42501","details":null,"hint":null,"message":"permission denied"}"""
        val answer =
            listOf(
                "HTTP/1.1 $status Refused",
                "Content-Type: application/json",
                "Content-Length: ${body.length}",
                "Connection: close",
                "",
                body,
            ).joinToString("\r\n")
        getOutputStream().write(answer.toByteArray())
    }

    /** A database of which only the upload queue is used. */
    private fun databaseWith(queue: CrudTransaction) =
        Proxy.newProxyInstance(javaClass.classLoader, arrayOf(PowerSyncDatabase::class.java)) { _, method, _ ->
            check(method.name == "getNextCrudTransaction") { "not used: ${method.name}" }
            queue
        } as PowerSyncDatabase
}
