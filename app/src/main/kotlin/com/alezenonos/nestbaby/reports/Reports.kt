package com.alezenonos.nestbaby.reports

import com.alezenonos.nestbaby.photos.ServerUnreachable
import com.alezenonos.nestbaby.reminders.KeyValues
import io.github.jan.supabase.exceptions.HttpRequestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.net.ssl.SSLException

private const val DAYS_BEFORE_ASKING = 7L
private const val YES = "yes"
private const val FIRST_DAY = "first_day"
private const val ANSWERED = "answered"
private const val CRASHES = "crashes"
private const val USAGE = "usage"
private const val NUMBER = "number"
private const val WEEK = "week"
private const val LAST = "last_"

/**
 * What the screens show: which reports are on, whether to ask ([asking]), the phone's random [number] while
 * one is on, and the last report of each kind that was sent, in plain lines.
 * [parent] is false while no parent is signed in, when nothing can be chosen.
 */
data class ReportsState(
    val parent: Boolean = false,
    val crashes: Boolean = false,
    val usage: Boolean = false,
    val asking: Boolean = false,
    val number: String? = null,
    val lastCrash: List<String>? = null,
    val lastSummary: List<String>? = null,
)

/** The phone's clock and calendar, for tests to set. */
class ReportsClock(
    val now: () -> Instant = Instant::now,
    val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    fun today(): LocalDate = now().atZone(zone()).toLocalDate()
}

/**
 * This phone's crash reports and usage summaries, each off until its parent switches it on. Nothing is
 * counted, kept or sent before that, for a guest, or after sign-out. [remindersOn] says whether any reminder is.
 */
class Reports(
    private val store: KeyValues,
    private val queue: ReportQueue,
    private val writer: ReportWriter,
    private val clock: ReportsClock = ReportsClock(),
    private val newNumber: () -> String = ::randomNumber,
    private val remindersOn: () -> Boolean = { false },
) {
    private val shown = MutableStateFlow(store.reportsState(clock.zone()))
    val state: StateFlow<ReportsState> = shown.asStateFlow()

    // Whether a parent is signed in; until that is known nothing is counted.
    private var parent = false

    // Failures already reported today, so one that repeats on every try is told once.
    private val told = mutableSetOf<String>()

    /** Who uses this phone now: a parent, or a guest, who is never asked and whose phone reports nothing. */
    @Synchronized
    fun signedIn(isParent: Boolean) {
        if (!isParent && store.get(FIRST_DAY) != null) forget()
        parent = isParent
        shown.value = shown.value.copy(parent = isParent)
        opened()
    }

    /** The app came to the front. */
    @Synchronized
    fun opened() {
        if (!parent) return
        val today = clock.today()
        val first = store.get(FIRST_DAY)?.let(LocalDate::parse) ?: today.also { store.put(FIRST_DAY, it.toString()) }
        val due = store.get(ANSWERED) == null && !today.isBefore(first.plusDays(DAYS_BEFORE_ASKING))
        shown.value = shown.value.copy(asking = due)
        count { it.opened(today) }
        if (remindersOn()) count { it.used(Part.REMINDERS) }
    }

    /** The parent's choice, from the card on Today or the switches. */
    @Synchronized
    fun choose(
        crashes: Boolean,
        usage: Boolean,
    ) {
        if (!parent) return
        store.put(ANSWERED, YES)
        store.put(CRASHES, YES.takeIf { crashes })
        store.put(USAGE, YES.takeIf { usage })
        if (!crashes) drop(ReportKind.CRASH)
        if (!usage) {
            drop(ReportKind.SUMMARY)
            store.put(WEEK, null)
        }
        val number = (store.get(NUMBER) ?: newNumber()).takeIf { crashes || usage }
        store.put(NUMBER, number)
        shown.value = store.reportsState(clock.zone()).copy(parent = true)
        opened()
    }

    /** Changes this week's count; the first change in a new week makes last week's summary ready to go. */
    @Synchronized
    fun count(change: (WeekCount) -> WeekCount) {
        val number = shown.value.number?.takeIf { shown.value.usage && parent } ?: return
        val fresh = WeekCount.of(clock.today())
        val kept = store.get(WEEK)?.let(WeekCount::read)
        if (kept != null && kept.monday < fresh.monday) queue.add(ReportKind.SUMMARY, writer.summary(number, kept))
        store.put(WEEK, change(kept?.takeIf { it.monday >= fresh.monday } ?: fresh).text())
    }

    /** The server refused a change, with its error [code]. */
    @Synchronized
    fun refused(code: String) {
        count { it.problem() }
        failed(SyncRefused(code))
    }

    /** The app is about to close because of [error]. */
    @Synchronized
    fun crashed(error: Throwable) = report(error, closed = true)

    /** The app met [error] and carried on. A lost connection is not a fault, so it is not reported. */
    @Synchronized
    fun failed(error: Throwable) {
        if (!shown.value.crashes || error.isLostConnection()) return
        val call = error.stackTrace.firstOrNull()
        val code = (error as? SyncRefused)?.code
        if (told.add("${clock.today()} ${error.javaClass.name} $code ${call?.className} ${call?.lineNumber}")) {
            report(error, closed = false)
        }
    }

    /** Shows the parent the [report] that was just sent. */
    @Synchronized
    fun sent(
        kind: ReportKind,
        report: String,
    ) {
        val on = if (kind == ReportKind.CRASH) shown.value.crashes else shown.value.usage
        if (!on) return
        store.put(LAST + kind.name, report)
        val now = shown.value
        shown.value = store.reportsState(clock.zone()).copy(parent = now.parent, asking = now.asking)
    }

    /** Forgets everything, as when the parent signs out. */
    @Synchronized
    fun forget() {
        parent = false
        store.clear()
        ReportKind.entries.forEach(queue::clear)
        told.clear()
        shown.value = ReportsState()
    }

    private fun drop(kind: ReportKind) {
        queue.clear(kind)
        store.put(LAST + kind.name, null)
    }

    private fun report(
        error: Throwable,
        closed: Boolean,
    ) {
        val number = shown.value.number?.takeIf { shown.value.crashes } ?: return
        queue.add(ReportKind.CRASH, writer.crash(number, error, closed, clock.now()))
    }
}

/** The parent's choice and the last reports sent, as kept in this store; whether to ask is worked out apart. */
private fun KeyValues.reportsState(zone: ZoneId): ReportsState {
    fun last(kind: ReportKind) = get(LAST + kind.name)?.let { readable(it, zone) }
    return ReportsState(
        crashes = get(CRASHES) != null,
        usage = get(USAGE) != null,
        number = get(NUMBER),
        lastCrash = last(ReportKind.CRASH),
        lastSummary = last(ReportKind.SUMMARY),
    )
}

private fun Throwable.isLostConnection(): Boolean =
    generateSequence(this) { it.cause }.take(MOST_LINKS).any { link -> CONNECTION_ERRORS.any { it.isInstance(link) } }

private const val MOST_LINKS = 10

// Not every IOException: a file that cannot be read or written is one too, and worth knowing.
private val CONNECTION_ERRORS =
    listOf(
        SocketException::class,
        SocketTimeoutException::class,
        UnknownHostException::class,
        SSLException::class,
        HttpRequestException::class,
        HttpRequestTimeoutException::class,
        ServerUnreachable::class,
    )
private const val NUMBER_BYTES = 8

/** A new random number of 16 hexadecimal digits, made from nothing about the phone or the parent. */
private fun randomNumber(): String {
    val bytes = ByteArray(NUMBER_BYTES).also(SecureRandom()::nextBytes)
    return bytes.joinToString("") { "%02x".format(it) }
}
