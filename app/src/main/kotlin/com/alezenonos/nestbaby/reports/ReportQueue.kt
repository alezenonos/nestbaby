package com.alezenonos.nestbaby.reports

import java.io.File
import java.io.IOException

/** The two kinds of report; a parent chooses each on its own. */
enum class ReportKind { CRASH, SUMMARY }

/**
 * Reports waiting to go, a file each in [folder], oldest first. Files rather than preferences: a crash
 * report must be on the phone before the app closes.
 */
class ReportQueue(
    private val folder: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** One waiting report. */
    class Waiting(
        val kind: ReportKind,
        private val file: File,
    ) {
        /** What it holds, or null once it was cleared. */
        fun read(): String? =
            try {
                file.readText()
            } catch (_: IOException) {
                null
            }

        fun remove() {
            file.delete()
        }
    }

    /** Keeps [report], unless [MOST] of its [kind] wait already or the phone cannot write it, as when full. */
    fun add(
        kind: ReportKind,
        report: String,
    ) {
        val names = names()
        if (names.count { it.endsWith(kind.name) } >= MOST) return
        val after = names.lastOrNull()?.substringBefore(SEPARATOR)?.toLong() ?: 0
        val file = File(folder, "${maxOf(clock(), after + 1)}$SEPARATOR${kind.name}")
        val unfinished = File(folder, "writing")
        try {
            folder.mkdirs()
            // Renamed once whole, so a report is never sent half-written.
            unfinished.writeText(report)
            unfinished.renameTo(file)
        } catch (_: IOException) {
            unfinished.delete()
        }
    }

    fun waiting(): List<Waiting> =
        names().map { name ->
            Waiting(ReportKind.valueOf(name.substringAfter(SEPARATOR)), File(folder, name))
        }

    /** Removes every waiting report of [kind]. */
    fun clear(kind: ReportKind) = waiting().filter { it.kind == kind }.forEach { it.remove() }

    private fun names(): List<String> =
        folder
            .list()
            .orEmpty()
            .filter { SEPARATOR in it }
            .sortedBy { it.substringBefore(SEPARATOR).toLong() }

    companion object {
        const val MOST = 20
        private const val SEPARATOR = "-"
    }
}
