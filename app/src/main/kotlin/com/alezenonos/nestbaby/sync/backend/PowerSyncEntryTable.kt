package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.logbook.EntryEdit
import com.alezenonos.nestbaby.logbook.EntryRow
import com.alezenonos.nestbaby.logbook.EntryTable
import com.powersync.PowerSyncDatabase
import com.powersync.db.SqlCursor
import com.powersync.db.getString
import com.powersync.db.getStringOptional
import com.powersync.db.internal.PowerSyncTransaction
import kotlinx.coroutines.flow.Flow

/** The phone's `entry` table in the synced database; every change here is queued for upload. */
class PowerSyncEntryTable(
    private val database: PowerSyncDatabase,
) : EntryTable {
    override fun rows(
        familyId: String,
        childId: String,
    ): Flow<List<EntryRow>> =
        database.watch(
            "$SELECT WHERE family_id = ? AND child_id = ? AND $NOT_UNDONE ORDER BY occurred_at DESC",
            listOf(familyId, childId),
        ) { rowAt(it) }

    override suspend fun insert(row: EntryRow) {
        database.execute(INSERT, row.values())
    }

    override suspend fun update(
        id: String,
        edit: (EntryRow) -> EntryEdit,
    ) {
        database.writeTransaction { tx -> tx.save(id, edit) }
    }

    override suspend fun switch(
        id: String,
        edit: (EntryRow) -> EntryEdit?,
        next: EntryRow,
    ) {
        database.writeTransaction { tx ->
            if (tx.save(id, edit)) tx.execute(INSERT, next.values())
        }
    }

    /** Whether [edit] had a change for the row with [id], and it was saved. */
    private fun PowerSyncTransaction.save(
        id: String,
        edit: (EntryRow) -> EntryEdit?,
    ): Boolean {
        val change = getOptional("$SELECT WHERE id = ?", listOf(id), ::rowAt)?.let(edit) ?: return false
        val (sql, values) = updateOf(change)
        execute(sql, values)
        return true
    }

    private fun rowAt(cursor: SqlCursor) =
        EntryRow(
            id = cursor.getString("id"),
            familyId = cursor.getString("family_id"),
            childId = cursor.getString("child_id"),
            type = cursor.getStringOptional("type").orEmpty(),
            occurredAt = cursor.getStringOptional("occurred_at").orEmpty(),
            timeZone = cursor.getStringOptional("time_zone").orEmpty(),
            details = cursor.getStringOptional("details").orEmpty(),
            authorId = cursor.getStringOptional("author_id").orEmpty(),
            updatedBy = cursor.getStringOptional("updated_by"),
            createdAt = cursor.getStringOptional("created_at"),
            updatedAt = cursor.getStringOptional("updated_at"),
            endedAt = cursor.getStringOptional("ended_at"),
            importId = cursor.getStringOptional("import_id"),
        )

    private fun EntryRow.values(): List<String?> {
        val times = listOf(occurredAt, timeZone)
        return listOf(id, familyId, childId, type) + times + listOf(details, authorId, endedAt)
    }

    // Only the columns that changed are written, so the upload carries only those.
    private fun updateOf(edit: EntryEdit): Pair<String, List<String?>> {
        val columns =
            listOf(
                "type" to edit.type,
                "occurred_at" to edit.occurredAt,
                "time_zone" to edit.timeZone,
                "details" to edit.details,
                "ended_at" to edit.endedAt,
                "updated_by" to edit.updatedBy,
                "updated_at" to edit.updatedAt,
            ).filter { it.second != null }
        val changed = columns.joinToString { "${it.first} = ?" }
        return "UPDATE entry SET $changed WHERE id = ?" to columns.map { it.second } + edit.id
    }

    override suspend fun delete(id: String) {
        database.execute("DELETE FROM entry WHERE id = ?", listOf(id))
    }

    private companion object {
        const val SELECT =
            "SELECT id, family_id, child_id, type, occurred_at, time_zone, details, author_id, " +
                "updated_by, created_at, updated_at, ended_at, import_id FROM entry"
        const val INSERT =
            "INSERT INTO entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id, ended_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)"
    }
}
