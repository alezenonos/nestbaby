package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.importing.ImportBatch
import com.alezenonos.nestbaby.importing.ImportChanges
import com.alezenonos.nestbaby.importing.ImportTable
import com.alezenonos.nestbaby.logbook.EntryRow
import com.powersync.PowerSyncDatabase
import com.powersync.db.getString
import com.powersync.db.getStringOptional
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** Leaves out the rows of `entry`, `memory` or `health_item` that an undone import brought in. */
internal const val NOT_UNDONE =
    "(import_id IS NULL OR import_id NOT IN (SELECT id FROM import_batch WHERE undone_at IS NOT NULL))"

/** The phone's `import_batch` table, and the records each import brings in. */
class PowerSyncImportTable(
    private val database: PowerSyncDatabase,
) : ImportTable {
    override fun batches(familyId: String): Flow<List<ImportBatch>> =
        database.watch(
            "SELECT id, family_id, created_by, created_at, undone_at, " +
                "(SELECT count(*) FROM entry WHERE import_id = import_batch.id) + " +
                "(SELECT count(*) FROM memory WHERE import_id = import_batch.id) + " +
                "(SELECT count(*) FROM health_item WHERE import_id = import_batch.id) AS records " +
                "FROM import_batch WHERE family_id = ? ORDER BY created_at DESC",
            listOf(familyId),
        ) { cursor ->
            ImportBatch(
                id = cursor.getString("id"),
                familyId = cursor.getString("family_id"),
                createdBy = cursor.getStringOptional("created_by").orEmpty(),
                createdAt = cursor.getStringOptional("created_at").orEmpty(),
                undoneAt = cursor.getStringOptional("undone_at"),
                records = cursor.getLong(RECORDS)?.toInt() ?: 0,
            )
        }

    override suspend fun known(familyId: String): Map<String, String?> =
        database
            .getAll(
                "SELECT r.id, b.id FROM (SELECT id, family_id, import_id FROM entry " +
                    "UNION ALL SELECT id, family_id, import_id FROM memory " +
                    "UNION ALL SELECT id, family_id, import_id FROM health_item) r " +
                    "LEFT JOIN import_batch b ON b.id = r.import_id AND b.undone_at IS NOT NULL " +
                    "WHERE r.family_id = ?",
                listOf(familyId),
            ) { cursor -> cursor.getString(0).orEmpty() to cursor.getString(1) }
            .toMap()

    override suspend fun logged(
        familyId: String,
        childId: String,
    ): List<EntryRow> = PowerSyncEntryTable(database).rows(familyId, childId).first()

    // One transaction, so closing the app halfway leaves everything or nothing. The import comes first:
    // it uploads in this order, and the server only takes records of an import it has.
    override suspend fun save(changes: ImportChanges) {
        database.writeTransaction { tx ->
            changes.batch?.let {
                tx.execute(
                    "INSERT INTO import_batch (id, family_id, created_by, created_at) VALUES (?, ?, ?, ?)",
                    listOf(it.id, it.familyId, it.createdBy, it.createdAt),
                )
            }
            changes.bringBack.forEach { tx.execute(SET_UNDONE, listOf(null, it)) }
            changes.rows.entries.forEach { row ->
                tx.execute(
                    "INSERT INTO entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id, " +
                        "ended_at, import_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    with(row) {
                        listOf(id, familyId, childId, type, occurredAt, timeZone, details, authorId, endedAt, importId)
                    },
                )
            }
            changes.rows.memories.forEach { row ->
                tx.execute(
                    "INSERT INTO memory (id, family_id, child_id, title, occurred_on, note, author_id, import_id, " +
                        "photo_names, festive) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    with(row) {
                        listOf(id, familyId, childId, title, occurredOn, note, authorId, importId, photoNames, festive)
                    },
                )
            }
            changes.rows.health.forEach { tx.execute(INSERT_HEALTH, it.values()) }
        }
    }

    override suspend fun setUndone(
        importId: String,
        undoneAt: String?,
    ) {
        database.execute(SET_UNDONE, listOf(undoneAt, importId))
    }

    private companion object {
        const val RECORDS = 5
        const val SET_UNDONE = "UPDATE import_batch SET undone_at = ? WHERE id = ?"
    }
}
