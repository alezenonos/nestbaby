package com.alezenonos.nestbaby.printing

import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.newestFirst
import com.alezenonos.nestbaby.logbook.plural
import com.alezenonos.nestbaby.logbook.writer
import java.io.Serializable
import java.time.LocalDate

/** Which memories to print: every one, those of the last 12 months, or the ones the parent ticks. */
enum class PrintChoice { ALL, YEAR, PICKED }

/** What the parent chose to print: a [choice], and the ids they ticked for [PrintChoice.PICKED]. */
data class PrintPicks(
    val choice: PrintChoice = PrintChoice.PICKED,
    private val picked: Set<String> = emptySet(),
) : Serializable {
    /** The ids of the [memories] that print, as of [today]. */
    fun ticked(
        memories: List<Memory>,
        today: LocalDate,
    ): Set<String> =
        memories
            .filter {
                when (choice) {
                    PrintChoice.ALL -> true
                    PrintChoice.YEAR -> it.date > today.minusYears(1)
                    PrintChoice.PICKED -> it.id in picked
                }
            }.map { it.id }
            .toSet()

    /** Another [choice]; what was ticked by hand is kept for coming back to it. */
    fun choose(choice: PrintChoice): PrintPicks = copy(choice = choice)

    /** Ticks the memory [id], or takes it off, and leaves the others of [memories] as they are shown. */
    fun toggle(
        id: String,
        memories: List<Memory>,
        today: LocalDate,
    ): PrintPicks {
        val now = ticked(memories, today)
        return PrintPicks(picked = if (id in now) now - id else now + id)
    }

    private companion object {
        private const val serialVersionUID = 1L
    }
}

/** The memories with these [ids], the earliest first, as pages of a book run. */
fun List<Memory>.toPrint(ids: Set<String>): List<Memory> = filter { it.id in ids }.newestFirst().reversed()

/** What the print button says for this many memories. */
fun printLabel(count: Int): String =
    when (count) {
        0 -> "Print"
        else -> "Print ${memoriesText(count)}"
    }

/** "57 memories". */
fun memoriesText(count: Int): String = if (count == 1) "1 memory" else "$count memories"

/** What to ask before going on ("Print", or "Save") without [count] photos. */
fun missingQuestion(
    count: Int,
    goOn: String = "Print",
): String {
    val (are, them) = if (count == 1) "isn't" to "it" else "aren't" to "them"
    return "${plural(count.toLong(), "photo")} $are on this phone. $goOn without $them?"
}

/** "Written by Sam" for paper, where "You" would mean nobody: [me] is the signed-in parent's own name. */
fun Memory.writtenBy(me: String?): String? = (if (by == YOU) me else writer)?.let { "Written by $it" }
