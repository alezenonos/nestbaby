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
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/** The phone's table of entries, as the store needs it. */
interface EntryTable {
    /** Every row of [familyId], again after each change. */
    fun rows(familyId: String): Flow<List<EntryRow>>

    suspend fun insert(row: EntryRow)

    /**
     * Saves [row]'s type, time, time zone, details, `updated_by` and `updated_at` over the row with its id.
     * Family, child and author never change.
     */
    suspend fun update(row: EntryRow)

    suspend fun delete(id: String)
}

/**
 * An [EntryStore] kept in the phone's database, so entries survive closing the app and sync to the family.
 * While [context] is null (nobody signed in, or no family yet) the book is empty and changes are ignored.
 * Times are shown on the clock of [zone], read afresh each time the book is rebuilt.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DatabaseEntryStore(
    private val table: EntryTable,
    context: Flow<LogContext?>,
    private val scope: CoroutineScope,
    private val now: () -> Instant = Instant::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) : EntryStore {
    private val current: StateFlow<LogContext?> = context.stateIn(scope, SharingStarted.Eagerly, null)

    override val book: StateFlow<Logbook> =
        current
            .flatMapLatest { ctx ->
                if (ctx == null) {
                    flowOf(EMPTY)
                } else {
                    table.rows(ctx.familyId).map { rows -> Logbook(rows.mapNotNull { it.toEntry(ctx, zone()) }) }
                }
            }.stateIn(scope, SharingStarted.Eagerly, EMPTY)

    override fun add(entry: Entry) = write { table.insert(entry.toRow(it, zone())) }

    // Who changed it is the signed-in parent, whatever [by] says; the server records the same on upload.
    override fun update(
        entry: Entry,
        by: String,
    ) = write { ctx ->
        table.update(entry.toRow(ctx, zone()).copy(updatedBy = ctx.authorId, updatedAt = now().toString()))
    }

    override fun delete(id: String) = write { table.delete(id) }

    private fun write(change: suspend (LogContext) -> Unit) {
        val ctx = current.value ?: return
        scope.launch { change(ctx) }
    }

    private companion object {
        val EMPTY = Logbook(emptyList())
    }
}
