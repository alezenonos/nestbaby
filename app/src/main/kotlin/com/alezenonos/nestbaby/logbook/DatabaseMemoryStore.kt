package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Instant

/** The phone's table of memories, as the store needs it. */
interface MemoryTable {
    /** Every row of [childId] in [familyId], again after each change. */
    fun rows(
        familyId: String,
        childId: String,
    ): Flow<List<MemoryRow>>

    suspend fun insert(row: MemoryRow)

    /** Saves [edit] over the row with its id. Family, child and author never change. */
    suspend fun update(edit: MemoryEdit)

    suspend fun delete(id: String)
}

/**
 * A [MemoryStore] kept in the phone's database, so memories survive closing the app and sync to the
 * family. While [context] is null (nobody signed in, or no family yet) there are none, and a change is
 * kept until the family is known. Changes are saved one at a time, in the order they were made.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DatabaseMemoryStore(
    private val table: MemoryTable,
    context: Flow<LogContext?>,
    scope: CoroutineScope,
    private val now: () -> Instant = Instant::now,
) : MemoryStore {
    private val writes = FamilyWrites(context, scope)

    // The memories on show, by id, so an edit without its original can tell which fields changed.
    @Volatile private var shown = emptyMap<String, Memory>()

    override val memories: StateFlow<List<Memory>> =
        writes.current
            .flatMapLatest { ctx ->
                if (ctx == null) {
                    flowOf(emptyList())
                } else {
                    table.rows(ctx.familyId, ctx.childId).map { rows -> show(rows, ctx) }
                }
            }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    override fun add(memory: Memory) = writes.write(memory.id) { table.insert(memory.toRow(it, now().toString())) }

    // Who changed it is the signed-in parent, whatever [by] says; the server records the same on upload.
    override fun update(
        memory: Memory,
        by: String,
        original: Memory?,
    ) = writes.write(memory.id) { ctx ->
        val before = original ?: shown[memory.id]
        table.update(
            MemoryEdit(
                id = memory.id,
                title = memory.title.takeUnless { it == before?.title },
                occurredOn = memory.date.toString().takeUnless { memory.date == before?.date },
                note = memory.note.takeUnless { it == before?.note },
                updatedBy = ctx.authorId,
                updatedAt = now().toString(),
                festive =
                    memory.festive
                        ?.key
                        .orEmpty()
                        .takeUnless { memory.festive == before?.festive },
            ),
        )
    }

    override fun delete(id: String) = writes.write(id) { table.delete(id) }

    private fun show(
        rows: List<MemoryRow>,
        ctx: LogContext,
    ): List<Memory> {
        val all = rows.mapNotNull { it.toMemory(ctx) }
        shown = all.associateBy { it.id }
        return all.newestFirst()
    }
}
