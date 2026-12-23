package com.alezenonos.nestbaby.reports

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val ACCEPTED = 200..299

// Timed out, too many at once, or the service's own trouble.
private val TRY_LATER = setOf(408, 429) + (500..599)

/**
 * Sends the waiting reports of [queue], oldest first. [post] sends one and gives the answer's status, or null
 * without a connection. A report the service will never take is dropped; the rest wait for next time.
 */
class ReportSender(
    private val queue: ReportQueue,
    private val post: suspend (report: String) -> Int?,
) {
    private val sending = Mutex()

    /** Sends what waits, telling [onSent] of each report the service took. */
    suspend fun send(onSent: (ReportKind, String) -> Unit) =
        sending.withLock {
            for (waiting in queue.waiting()) {
                // Null when cleared meanwhile: the parent switched it off.
                val report = waiting.read()
                if (report != null && !settled(waiting, report, onSent)) break
            }
        }

    /** Whether the service took or refused [report] for good; false when it should be tried again later. */
    private suspend fun settled(
        waiting: ReportQueue.Waiting,
        report: String,
        onSent: (ReportKind, String) -> Unit,
    ): Boolean {
        val status = post(report)
        if (status == null || status in TRY_LATER) return false
        waiting.remove()
        if (status in ACCEPTED) onSent(waiting.kind, report)
        return true
    }
}
