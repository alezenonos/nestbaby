package com.alezenonos.nestbaby.reports

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.NappyKind
import com.alezenonos.nestbaby.reminders.MemoryKeyValues
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import javax.net.ssl.SSLHandshakeException

class ReportsTest {
    @TempDir lateinit var folder: File

    private val store = MemoryKeyValues()

    // A Monday.
    private var now = Instant.parse("2027-01-11T09:00:00Z")
    private var numbers = 0
    private var remindersOn = false
    private val queue by lazy { ReportQueue(File(folder, "reports")) }
    private val writer = ReportWriter("key", PhoneFacts("0.4.0", "16", "Google", "Pixel 9"))

    private val clock = ReportsClock({ now }, { ZoneOffset.UTC })

    private fun reports() = Reports(store, queue, writer, clock, { "number-${++numbers}" }) { remindersOn }

    private fun parent() = reports().apply { signedIn(isParent = true) }

    private fun waiting(kind: ReportKind) = queue.waiting().filter { it.kind == kind }.map { it.read().orEmpty() }

    private fun summaries() = waiting(ReportKind.SUMMARY).map { readable(it, ZoneOffset.UTC) }

    private fun later(days: Long) {
        now += Duration.ofDays(days)
    }

    private val nappy = Entry.Nappy(LocalDateTime.of(2027, 1, 11, 3, 40), "You", NappyKind.WET, rash = false)

    @Test
    fun `nothing is counted, kept or sent before a yes`() {
        val reports = parent()
        reports.saved(nappy)
        reports.refused("23514")
        reports.crashed(IllegalStateException())
        later(7)
        reports.opened()
        assertTrue(queue.waiting().isEmpty())
        assertNull(reports.state.value.number)
        assertNull(store.get("week"))
    }

    @Test
    fun `a parent is asked a week after first opening the app, not before`() {
        val reports = parent()
        assertFalse(reports.state.value.asking)
        later(6)
        reports.opened()
        assertFalse(reports.state.value.asking)
        later(1)
        reports.opened()
        assertTrue(reports.state.value.asking)
    }

    @Test
    fun `a parent who said no is not asked again`() {
        parent()
        later(7)
        val reports = parent()
        reports.choose(crashes = false, usage = false)
        assertEquals(ReportsState(parent = true), reports.state.value)
        later(30)
        assertFalse(parent().state.value.asking)
    }

    @Test
    fun `a choice is kept when the app closes`() {
        parent().choose(crashes = true, usage = false)
        assertEquals(ReportsState(parent = true, crashes = true, number = "number-1"), parent().state.value)
    }

    @Test
    fun `last week's summary is ready once the app opens in a new week`() {
        remindersOn = true
        val reports = parent()
        reports.choose(crashes = false, usage = true)
        reports.saved(nappy)
        reports.used(Part.IMPORT)
        reports.left(Part.GROWTH)
        reports.refused("23514")
        assertTrue(summaries().isEmpty())
        later(7)
        remindersOn = false
        reports.opened()
        val expected =
            listOf(
                "Week of 2027-01-11",
                "Days opened: 1 to 2",
                "Entries saved: 1 to 10",
                "Used: nappies, reminders, import",
                "Forms left unsaved: growth (a few)",
                "Sync problems: a few",
                "NestBaby 0.4.0",
            )
        assertEquals(listOf(expected), summaries())
        later(7)
        reports.opened()
        assertEquals("Used: none", summaries()[1][3])
    }

    @Test
    fun `a phone off for a month sends one summary, for its last week`() {
        val reports = parent()
        reports.choose(crashes = false, usage = true)
        later(30)
        reports.opened()
        assertEquals(listOf("Week of 2027-01-11"), summaries().map { it.first() })
    }

    @Test
    fun `a crash is reported only while crash reports are on`() {
        val reports = parent()
        reports.choose(crashes = false, usage = true)
        reports.crashed(IllegalStateException())
        assertTrue(waiting(ReportKind.CRASH).isEmpty())
        reports.choose(crashes = true, usage = true)
        reports.crashed(IllegalStateException())
        assertEquals("The app closed", readable(waiting(ReportKind.CRASH).single(), ZoneOffset.UTC)[2])
    }

    @Test
    fun `the same failure is told once a day, and a lost connection never`() {
        val reports = parent()
        reports.choose(crashes = true, usage = false)
        val failure = IllegalStateException()
        reports.failed(failure)
        reports.failed(failure)
        val cutOff = SSLHandshakeException("cut off")
        val lost = listOf(UnknownHostException(), ConnectException(), SocketTimeoutException(), cutOff)
        for (error in lost) {
            reports.failed(error)
            reports.failed(IllegalStateException(error))
        }
        assertEquals(1, waiting(ReportKind.CRASH).size)
        later(1)
        reports.failed(failure)
        assertEquals(2, waiting(ReportKind.CRASH).size)
    }

    @Test
    fun `a file that cannot be read or written is a failure, not a lost connection`() {
        val reports = parent()
        reports.choose(crashes = true, usage = false)
        reports.failed(FileNotFoundException())
        reports.failed(IOException())
        assertEquals(2, waiting(ReportKind.CRASH).size)
    }

    @Test
    fun `a failure from before the yes is told when it happens again after it`() {
        val reports = parent()
        val failure = IllegalStateException()
        reports.failed(failure)
        reports.choose(crashes = true, usage = false)
        reports.failed(failure)
        assertEquals(1, waiting(ReportKind.CRASH).size)
    }

    @Test
    fun `a finished week still goes when many crash reports wait`() {
        val reports = parent()
        reports.choose(crashes = true, usage = true)
        repeat(ReportQueue.MOST + 1) { reports.crashed(IllegalStateException()) }
        assertEquals(ReportQueue.MOST, waiting(ReportKind.CRASH).size)
        later(7)
        reports.opened()
        assertEquals(1, summaries().size)
    }

    @Test
    fun `the switches are only for a signed-in parent`() {
        val reports = parent()
        assertTrue(reports.state.value.parent)
        reports.choose(crashes = true, usage = true)
        assertTrue(reports.state.value.parent)
        reports.signedIn(isParent = false)
        assertFalse(reports.state.value.parent)
    }

    @Test
    fun `two refusals for different reasons are two reports`() {
        val reports = parent()
        reports.choose(crashes = true, usage = false)
        reports.refused("23514")
        reports.refused("23514")
        reports.refused("42501")
        assertEquals(2, waiting(ReportKind.CRASH).size)
    }

    @Test
    fun `switching one off drops only what waits for it`() {
        val reports = parent()
        reports.choose(crashes = true, usage = true)
        reports.crashed(IllegalStateException())
        later(7)
        reports.opened()
        reports.choose(crashes = false, usage = true)
        assertTrue(waiting(ReportKind.CRASH).isEmpty())
        assertEquals(1, summaries().size)
        assertEquals("number-1", reports.state.value.number)
        reports.choose(crashes = true, usage = false)
        assertTrue(summaries().isEmpty())
        assertNull(store.get("week"))
    }

    @Test
    fun `switching both off forgets the number, and a later yes gets a new one`() {
        val reports = parent()
        reports.choose(crashes = true, usage = true)
        reports.choose(crashes = false, usage = false)
        assertNull(reports.state.value.number)
        assertNull(store.get("number"))
        reports.choose(crashes = true, usage = false)
        assertEquals("number-2", reports.state.value.number)
    }

    @Test
    fun `signing out forgets everything`() {
        val reports = parent()
        reports.choose(crashes = true, usage = true)
        reports.crashed(IllegalStateException())
        reports.forget()
        reports.saved(nappy)
        reports.crashed(IllegalStateException())
        assertEquals(ReportsState(), reports.state.value)
        assertTrue(queue.waiting().isEmpty())
        assertEquals(ReportsState(parent = true), parent().state.value)
    }

    @Test
    fun `a parent who becomes a guest stops reporting, and a guest is never asked`() {
        parent().choose(crashes = true, usage = true)
        val reports = reports()
        reports.signedIn(isParent = false)
        later(30)
        reports.opened()
        reports.crashed(IllegalStateException())
        assertEquals(ReportsState(), reports.state.value)
        assertTrue(queue.waiting().isEmpty())
    }

    @Test
    fun `the parent can read the last report of each kind that was sent`() {
        val reports = parent()
        reports.choose(crashes = true, usage = true)
        reports.crashed(IllegalStateException())
        later(7)
        reports.opened()
        queue.waiting().forEach { reports.sent(it.kind, it.read().orEmpty()) }
        // At once on the open screen, and still there after the app closes.
        for (state in listOf(reports.state.value, reports().state.value)) {
            assertEquals("IllegalStateException", state.lastCrash?.first())
            assertEquals("Week of 2027-01-11", state.lastSummary?.first())
        }
        reports.choose(crashes = false, usage = true)
        assertNull(reports.state.value.lastCrash)
        assertEquals(
            "Week of 2027-01-11",
            reports.state.value.lastSummary
                ?.first(),
        )
    }

    @Test
    fun `a report sent just as its kind was switched off is not kept`() {
        val reports = parent()
        reports.choose(crashes = true, usage = true)
        val crash = writer.crash("n", IllegalStateException(), closed = true, at = now)
        val week = writer.summary("n", WeekCount.of(LocalDate.of(2027, 1, 11)))
        reports.choose(crashes = false, usage = true)
        reports.sent(ReportKind.CRASH, crash)
        assertNull(reports.state.value.lastCrash)
        reports.choose(crashes = true, usage = false)
        reports.sent(ReportKind.SUMMARY, week)
        assertNull(reports.state.value.lastSummary)
    }

    @Test
    fun `the number is 16 digits and different on each phone`() {
        fun number(): String {
            val own = Reports(MemoryKeyValues(), queue, writer)
            own.signedIn(isParent = true)
            own.choose(crashes = true, usage = false)
            return own.state.value.number
                .orEmpty()
        }
        val first = number()
        assertTrue(Regex("[0-9a-f]{16}").matches(first))
        assertNotEquals(first, number())
    }

    @Test
    fun `a handled failure goes to the listener`() {
        val heard = mutableListOf<Throwable>()
        val failure = IllegalStateException()
        HandledFailures.tell(failure)
        HandledFailures.listener = heard::add
        try {
            HandledFailures.tell(failure)
        } finally {
            HandledFailures.listener = null
        }
        assertEquals(listOf<Throwable>(failure), heard)
    }
}
