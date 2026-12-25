package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.Serializable
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** The longest title a memory may have, as the server allows. */
const val MEMORY_TITLE_LIMIT = 200

/** The longest note a memory may have, as the server allows. */
const val MEMORY_NOTE_LIMIT = 10_000

/**
 * A memory: a moment in the parents' own words. [by] wrote it ("You" for the signed-in parent) and
 * [changedBy] last changed it, when someone has. [written] is when it was first saved, used to order
 * memories of one date; null until it has been saved, which counts as the newest. [festive] is the decoration a
 * parent put on it, if any.
 */
data class Memory(
    val title: String,
    val date: LocalDate,
    val by: String,
    val note: String = "",
    val id: String = UUID.randomUUID().toString(),
    val changedBy: String? = null,
    val written: Instant? = null,
    val festive: Festive? = null,
) : Serializable {
    private companion object {
        private const val serialVersionUID = 2L
    }
}

/** Whether this memory can be saved on [today]: a title, both within their limits, and not dated later. */
fun Memory.canSave(today: LocalDate): Boolean =
    title.trim().length in 1..MEMORY_TITLE_LIMIT &&
        note.trim().length <= MEMORY_NOTE_LIMIT &&
        !date.isAfter(today)

/** This memory with the spaces around its title and note taken off, as it is saved. */
fun Memory.tidied(): Memory = copy(title = title.trim(), note = note.trim())

/** Who to name as the writer of this memory, or null when an import brought it in: it does not say who. */
val Memory.writer: String? get() = by.takeIf { it != ANOTHER_APP }

/** Who wrote this memory and, once someone else has changed it, who changed it last: "Written by Sam". */
fun Memory.authorLines(): List<String> {
    val other = changedBy?.takeIf { it != by }
    return listOfNotNull(writer?.let { "Written by $it" }, other?.let { "Last changed by $it" })
}

/** Newest date first; on one date, the one written last first. */
fun List<Memory>.newestFirst(): List<Memory> =
    sortedWith(compareByDescending<Memory> { it.date }.thenByDescending { it.written ?: Instant.MAX })

/** The memory with [id], or null. */
fun List<Memory>.withId(id: String): Memory? = firstOrNull { it.id == id }

/**
 * Where memories are kept. Screens read [memories] and change them only through this, so the phone's
 * database can take the place of the in-memory store without the screens changing.
 */
interface MemoryStore {
    /** Every memory, newest first, updated after each change. */
    val memories: StateFlow<List<Memory>>

    fun add(memory: Memory)

    /**
     * Saves [memory] over the one with the same id, recording [by] as who changed it. [original] is the
     * memory as the edit began, when known, so a store that keeps fields apart saves only those that differ.
     */
    fun update(
        memory: Memory,
        by: String,
        original: Memory? = null,
    )

    fun delete(id: String)
}

/** A [MemoryStore] held in memory only: nothing survives closing the app. */
class InMemoryMemoryStore(
    initial: List<Memory>,
) : MemoryStore {
    private val state = MutableStateFlow(initial.newestFirst())
    override val memories: StateFlow<List<Memory>> = state.asStateFlow()

    // Put first, so among memories not yet saved anywhere the newest leads its date.
    override fun add(memory: Memory) = state.update { (listOf(memory) + it).newestFirst() }

    override fun update(
        memory: Memory,
        by: String,
        original: Memory?,
    ) = state.update { all -> all.map { if (it.id == memory.id) memory.copy(changedBy = by) else it }.newestFirst() }

    override fun delete(id: String) = state.update { all -> all.filterNot { it.id == id } }
}
