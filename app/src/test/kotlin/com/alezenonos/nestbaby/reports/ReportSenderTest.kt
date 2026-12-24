package com.alezenonos.nestbaby.reports

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.net.ServerSocket
import kotlin.concurrent.thread

// Lines end as HTTP asks: carriage return, line feed.
private val OK = listOf("HTTP/1.1 200 OK", "Content-Length: 0", "", "").joinToString("\r\n")
private const val BODY = """{"a":1}"""

class ReportSenderTest {
    @TempDir lateinit var folder: File

    // One clock reading for all, as when several reports are made at once.
    private val queue by lazy { ReportQueue(File(folder, "reports")) { 1_000 } }
    private val posted = mutableListOf<String>()
    private val sent = mutableListOf<Pair<ReportKind, String>>()

    private fun left() = queue.waiting().map { it.read() }

    private fun send(answer: (String) -> Int?) =
        runTest {
            ReportSender(queue) {
                posted += it
                answer(it)
            }.send { kind, report -> sent += kind to report }
        }

    @Test
    fun `reports go oldest first and leave the phone once taken`() {
        queue.add(ReportKind.SUMMARY, "one")
        queue.add(ReportKind.CRASH, "two")
        send { 200 }
        assertEquals(listOf("one", "two"), posted)
        assertEquals(listOf(ReportKind.SUMMARY to "one", ReportKind.CRASH to "two"), sent)
        assertEquals(emptyList<String>(), left())
    }

    @Test
    fun `without a connection, or while the service has trouble, they wait`() {
        queue.add(ReportKind.CRASH, "one")
        queue.add(ReportKind.CRASH, "two")
        for (status in listOf(null, 408, 429, 500, 503)) send { status }
        assertEquals(List(5) { "one" }, posted)
        assertEquals(listOf("one", "two"), left())
        assertTrue(sent.isEmpty())
    }

    @Test
    fun `a report the service will never take is dropped, and the next one goes`() {
        queue.add(ReportKind.CRASH, "bad")
        queue.add(ReportKind.CRASH, "good")
        send { if (it == "bad") 400 else 200 }
        assertEquals(listOf(ReportKind.CRASH to "good"), sent)
        assertTrue(left().isEmpty())
    }

    @Test
    fun `a report cleared while another is going is never sent`() {
        queue.add(ReportKind.CRASH, "one")
        queue.add(ReportKind.SUMMARY, "two")
        send {
            queue.clear(ReportKind.SUMMARY)
            200
        }
        assertEquals(listOf("one"), posted)
    }

    @Test
    fun `only the cleared kind goes`() {
        queue.add(ReportKind.CRASH, "crash")
        queue.add(ReportKind.SUMMARY, "week")
        queue.clear(ReportKind.CRASH)
        assertEquals(listOf("week"), left())
    }

    @Test
    fun `at most twenty wait`() {
        repeat(21) { queue.add(ReportKind.CRASH, "$it") }
        assertEquals((0..19).map { "$it" }, left())
    }

    @Test
    fun `a report is posted as JSON, without naming the phone`() {
        ServerSocket(0).use { server ->
            var request = ""
            val answering =
                thread {
                    server.accept().use { socket ->
                        val input = socket.getInputStream()
                        while (!request.endsWith(BODY)) request += input.read().toChar()
                        socket.getOutputStream().write(OK.toByteArray())
                    }
                }
            runTest { assertEquals(200, post("http://127.0.0.1:${server.localPort}/e/", BODY)) }
            answering.join()
            assertTrue(request.startsWith("POST /e/ "))
            assertTrue(request.contains("Content-Type: application/json"))
            assertTrue(request.contains("User-Agent: NestBaby\r\n"))
        }
    }

    @Test
    fun `no connection gives no status`() {
        val closed = ServerSocket(0).use { it.localPort }
        runTest { assertNull(post("http://127.0.0.1:$closed/", "{}")) }
    }

    @Test
    fun `a phone that cannot write the report carries on without it`() {
        val inTheWay = File(folder, "taken").apply { writeText("a file, not a folder") }
        val full = ReportQueue(inTheWay)
        full.add(ReportKind.CRASH, "one")
        assertTrue(full.waiting().isEmpty())
    }

    @Test
    fun `a report still being written does not go`() {
        File(folder, "reports").mkdirs()
        File(folder, "reports/writing").writeText("half a rep")
        send { 200 }
        assertTrue(posted.isEmpty())
        queue.add(ReportKind.CRASH, "whole")
        assertEquals(listOf("whole"), left())
    }
}
