package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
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
    /** Every row of [childId] in [familyId], again after each change. */
    fun rows(
        familyId: String,
        childId: String,
    ): Flow<List<EntryRow>>

    suspend fun insert(row: EntryRow)

    /** Saves [edit] over the row with its id. Family, child and author never change. */
    suspend fun update(edit: EntryEdit)

    suspend fun delete(id: String)
}

/**
 * A change to one entry. A null time, time zone, details or end means that column is unchanged and is not
 * written, so one parent's change does not overwrite the other parent's change to another column.
 */
data class EntryEdit(
    val id: String,
    val type: String,
    val occurredAt: String?,
    val timeZone: String?,
    val details: String?,
    val updatedBy: String,
    val updatedAt: String,
    val endedAt: String? = null,
)

/**
 * An [EntryStore] kept in the phone's database, so entries survive closing the app and sync to the family.
 * While [context] is null (nobody signed in, or no family yet) the book is empty and changes are ignored.
 * Times are shown on the clock of [zone], read afresh each time the book is rebuilt.
 * Changes are saved one at a time, in the order they were made; one that fails does not stop the rest.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DatabaseEntryStore(
    private val table: EntryTable,
    context: Flow<LogContext?>,
    scope: CoroutineScope,
    private val now: () -> Instant = Instant::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) : EntryStore {
    // A context that is already known is used at once, so a change made before [scope] first runs is kept.
    private val current: StateFlow<LogContext?> =
        context as? StateFlow<LogContext?> ?: context.stateIn(scope, SharingStarted.Eagerly, null)

    // The rows on show, by id, so an edit can tell which columns changed.
    @Volatile private var shown = emptyMap<String, EntryRow>()
    private val writes = Channel<Write>(Channel.UNLIMITED)

    override val book: StateFlow<Logbook> =
        current
            .flatMapLatest { ctx ->
                if (ctx == null) {
                    flowOf(EMPTY)
                } else {
                    table.rows(ctx.familyId, ctx.childId).map { rows -> show(rows, ctx) }
                }
            }.stateIn(scope, SharingStarted.Eagerly, EMPTY)

    init {
        scope.launch { for (write in writes) save(write) }
    }

    override fun add(entry: Entry) = write { table.insert(entry.toRow(it, zone())) }

    // Who changed it is the signed-in parent, whatever [by] says; the server records the same on upload.
    override fun update(
        entry: Entry,
        by: String,
        original: Entry?,
    ) = write { ctx -> table.update(editOf(entry, original, ctx)) }

    override fun delete(id: String) = write { table.delete(id) }

    private fun show(
        rows: List<EntryRow>,
        ctx: LogContext,
    ): Logbook {
        shown = rows.associateBy { it.id }
        return Logbook(rows.mapNotNull { it.toEntry(ctx, zone()) })
    }

    // Compared with the entry as the edit began, so a change the other parent made meanwhile to another
    // field is not overwritten; without it, with the row on show now.
    private fun editOf(
        entry: Entry,
        original: Entry?,
        ctx: LogContext,
    ): EntryEdit {
        val row = entry.toRow(ctx, zone())
        val before = original ?: shown[entry.id]?.toEntry(ctx, zone())
        // Comparing the shown clock time, not the moment, keeps a dose-only edit from moving the entry on
        // the night the clocks go back, when one clock time is two moments.
        val sameTime = before?.at == entry.at
        val old = before?.toRow(ctx, zone())
        val sameDetails = old != null && sameJson(old.details, row.details)
        return EntryEdit(
            id = row.id,
            type = row.type,
            occurredAt = row.occurredAt.takeUnless { sameTime },
            timeZone = row.timeZone.takeUnless { sameTime },
            details = row.details.takeUnless { sameDetails },
            updatedBy = ctx.authorId,
            updatedAt = now().toString(),
            endedAt = row.endedAt.takeUnless { it == old?.endedAt },
        )
    }

    private fun write(change: suspend (LogContext) -> Unit) {
        val ctx = current.value ?: return
        writes.trySend(Write(ctx, change))
    }

    private suspend fun save(write: Write) {
        // A change made before signing out, or before moving to another family, is dropped rather than saved there.
        val now = current.value
        if (now?.familyId != write.context.familyId || now.authorId != write.context.authorId) return
        try {
            write.change(write.context)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (
            @Suppress("TooGenericExceptionCaught", "SwallowedException") failed: Exception,
        ) {
            // The phone's own database refused it (full, or closed while signing out): the entry stays as
            // the book shows it, and the changes after it are still saved.
        }
    }

    private class Write(
        val context: LogContext,
        val change: suspend (LogContext) -> Unit,
    )

    private companion object {
        val EMPTY = Logbook(emptyList())
    }
}
