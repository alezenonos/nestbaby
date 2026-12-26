package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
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

    /**
     * Saves what [edit] makes of the row with [id] as it is at that moment, with no other change in between; a row
     * that is gone stays gone. Family, child and author never change.
     */
    suspend fun update(
        id: String,
        edit: (EntryRow) -> EntryEdit,
    )

    /** Saves [edit] as [update] does and the new row [next], or neither, as when [edit] is null or its row is gone. */
    suspend fun switch(
        id: String,
        edit: (EntryRow) -> EntryEdit?,
        next: EntryRow,
    )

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
 * While [context] is null (nobody signed in, or no family yet) the book is empty; a change made then is kept
 * until the family is known.
 * Times are shown on the clock of [zone], read afresh each time the book is rebuilt, which [zoneChanges]
 * also does: after the phone's time zone changes, entries show on the new clock.
 * Changes are saved one at a time, in the order they were made; one that fails is kept and tried again
 * ([PhoneSaves]).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DatabaseEntryStore(
    private val table: EntryTable,
    context: Flow<LogContext?>,
    scope: CoroutineScope,
    private val now: () -> Instant = Instant::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    zoneChanges: Flow<Unit> = emptyFlow(),
) : EntryStore {
    private val writes = FamilyWrites(context, scope)

    override val book: StateFlow<Logbook> =
        writes.current
            .flatMapLatest { ctx ->
                if (ctx == null) {
                    flowOf(EMPTY)
                } else {
                    combine(table.rows(ctx.familyId, ctx.childId), zoneChanges.onStart { emit(Unit) }) { rows, _ ->
                        show(rows, ctx)
                    }
                }
            }.stateIn(scope, SharingStarted.Eagerly, EMPTY)

    override fun add(entry: Entry) {
        // The clock it was logged on, also when it is saved only later.
        val (zone, now) = zone() to now()
        writes.write(entry.id) { table.insert(entry.toRow(it, zone, now)) }
    }

    // Who changed it is the signed-in parent, whatever [by] says; the server records the same on upload.
    override fun update(
        entry: Entry,
        by: String,
        original: Entry?,
    ) {
        val clock = zone() to now()
        writes.write(entry.id) { ctx -> table.update(entry.id) { row -> editOf(entry, original, row, ctx, clock) } }
    }

    override fun switchSide(
        ended: Entry.Breastfeed,
        by: String,
        original: Entry.Breastfeed,
        next: Entry.Breastfeed,
    ) {
        val clock = zone() to now()
        val (zone, now) = clock
        writes.write(ended.id, next.id) { ctx ->
            val edit = { row: EntryRow ->
                val running = (row.toEntry(ctx, zone) as? Entry.Breastfeed)?.running == true
                if (running) editOf(ended, original, row, ctx, clock) else null
            }
            table.switch(ended.id, edit, next.toRow(ctx, zone, now))
        }
    }

    override fun delete(id: String) = writes.write(id) { table.delete(id) }

    private fun show(
        rows: List<EntryRow>,
        ctx: LogContext,
    ): Logbook {
        val moments = rows.mapNotNull { row -> instantOrNull(row.occurredAt)?.let { row.id to it } }.toMap()
        return Logbook(rows.mapNotNull { it.toEntry(ctx, zone()) }, moments)
    }

    // Compared with the entry as the edit began, so a change the other parent made meanwhile to another
    // field is not overwritten; without it, with the [stored] row as it is now.
    private fun editOf(
        entry: Entry,
        original: Entry?,
        stored: EntryRow,
        ctx: LogContext,
        clock: Pair<ZoneId, Instant>,
    ): EntryEdit {
        val (zone, made) = clock
        val before = original ?: stored.toEntry(ctx, zone)
        // Comparing the shown clock time, not the moment, keeps a dose-only edit from moving the entry on
        // the night the clocks go back, when one clock time is two moments.
        val sameTime = before?.at == entry.at
        val began = instantOrNull(stored.occurredAt).takeIf { sameTime } ?: entry.at.momentBy(made, zone)
        val row = entry.toRow(ctx, zone, made, began)
        val old = before?.toRow(ctx, zone, made)
        val details = mergedDetails(stored.details, before = old?.details, after = row.details)
        return EntryEdit(
            id = row.id,
            type = row.type,
            occurredAt = row.occurredAt.takeUnless { sameTime },
            timeZone = row.timeZone.takeUnless { sameTime },
            details = details.takeUnless { sameJson(it, stored.details) },
            updatedBy = ctx.authorId,
            updatedAt = now().toString(),
            endedAt = row.endedAt.takeUnless { sameTime && entry.lasted() == before.lasted() },
        )
    }

    private fun Entry.lasted() = (this as? Entry.Breastfeed)?.let { it.minutes to it.ended }

    private companion object {
        val EMPTY = Logbook(emptyList())
    }
}
