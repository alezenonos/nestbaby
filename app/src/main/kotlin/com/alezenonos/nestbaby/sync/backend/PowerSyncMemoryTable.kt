package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.logbook.MemoryEdit
import com.alezenonos.nestbaby.logbook.MemoryRow
import com.alezenonos.nestbaby.logbook.MemoryTable
import com.powersync.PowerSyncDatabase
import com.powersync.db.getString
import com.powersync.db.getStringOptional
import kotlinx.coroutines.flow.Flow

/** The phone's `memory` table in the synced database; every change here is queued for upload. */
class PowerSyncMemoryTable(
    private val database: PowerSyncDatabase,
) : MemoryTable {
    override fun rows(
        familyId: String,
        childId: String,
    ): Flow<List<MemoryRow>> =
        database.watch(
            "SELECT id, family_id, child_id, title, occurred_on, note, author_id, updated_by, created_at, " +
                "updated_at, import_id, photo_names, festive FROM memory " +
                "WHERE family_id = ? AND child_id = ? AND $NOT_UNDONE",
            listOf(familyId, childId),
        ) { cursor ->
            MemoryRow(
                id = cursor.getString("id"),
                familyId = cursor.getString("family_id"),
                childId = cursor.getString("child_id"),
                title = cursor.getStringOptional("title").orEmpty(),
                occurredOn = cursor.getStringOptional("occurred_on").orEmpty(),
                note = cursor.getStringOptional("note"),
                authorId = cursor.getStringOptional("author_id").orEmpty(),
                updatedBy = cursor.getStringOptional("updated_by"),
                createdAt = cursor.getStringOptional("created_at"),
                updatedAt = cursor.getStringOptional("updated_at"),
                importId = cursor.getStringOptional("import_id"),
                photoNames = cursor.getStringOptional("photo_names"),
                festive = cursor.getStringOptional("festive"),
            )
        }

    // The phone's own times are replaced by the server's when it saves the memory.
    override suspend fun insert(row: MemoryRow) {
        database.execute(
            "INSERT INTO memory (id, family_id, child_id, title, occurred_on, note, author_id, created_at, " +
                "updated_at, festive) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            with(row) {
                listOf(id, familyId, childId, title, occurredOn, note, authorId, createdAt, updatedAt, festive)
            },
        )
    }

    // Only the columns that changed are written, so the upload carries only those.
    override suspend fun update(edit: MemoryEdit) {
        val columns =
            listOf(
                "title" to edit.title,
                "occurred_on" to edit.occurredOn,
                "note" to edit.note,
                "festive" to edit.festive,
                "updated_by" to edit.updatedBy,
                "updated_at" to edit.updatedAt,
            ).filter { it.second != null }
        database.execute(
            "UPDATE memory SET ${columns.joinToString { "${it.first} = ?" }} WHERE id = ?",
            // No touch is null on the server, which knows no empty one.
            columns.map { (column, value) -> value.takeUnless { column == "festive" && it.isNullOrEmpty() } } + edit.id,
        )
    }

    override suspend fun delete(id: String) {
        database.execute("DELETE FROM memory WHERE id = ?", listOf(id))
    }
}
