package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.logbook.HealthRow
import com.alezenonos.nestbaby.logbook.HealthTable
import com.powersync.PowerSyncDatabase
import com.powersync.db.getString
import com.powersync.db.getStringOptional
import kotlinx.coroutines.flow.Flow

/** The phone's `health_item` table in the synced database; every change here is queued for upload. */
class PowerSyncHealthTable(
    private val database: PowerSyncDatabase,
) : HealthTable {
    override fun rows(
        familyId: String,
        childId: String,
    ): Flow<List<HealthRow>> =
        database.watch(
            "SELECT id, family_id, child_id, kind, name, note, cream, cream_when, audience, ended_on, author_id, " +
                "import_id FROM health_item WHERE family_id = ? AND child_id = ? AND $NOT_UNDONE",
            listOf(familyId, childId),
        ) { cursor ->
            HealthRow(
                id = cursor.getString("id"),
                familyId = cursor.getString("family_id"),
                childId = cursor.getString("child_id"),
                kind = cursor.getStringOptional("kind").orEmpty(),
                name = cursor.getStringOptional("name").orEmpty(),
                note = cursor.getStringOptional("note"),
                cream = cursor.getStringOptional("cream"),
                creamWhen = cursor.getStringOptional("cream_when"),
                audience = cursor.getStringOptional("audience").orEmpty(),
                endedOn = cursor.getStringOptional("ended_on"),
                authorId = cursor.getStringOptional("author_id").orEmpty(),
                importId = cursor.getStringOptional("import_id"),
            )
        }

    override suspend fun insert(row: HealthRow) {
        database.execute(INSERT_HEALTH, row.values())
    }

    // Only the columns that changed are written, so the upload carries only those. Their names come from
    // the app's own list, never from what anyone typed.
    override suspend fun update(
        id: String,
        changes: Map<String, String?>,
    ) {
        database.execute(
            "UPDATE health_item SET ${changes.keys.joinToString { "$it = ?" }} WHERE id = ?",
            changes.values + id,
        )
    }

    override suspend fun delete(id: String) {
        database.execute("DELETE FROM health_item WHERE id = ?", listOf(id))
    }
}

/** Adds a row, with the [values] of a [HealthRow]. */
internal const val INSERT_HEALTH =
    "INSERT INTO health_item (id, family_id, child_id, kind, name, note, cream, cream_when, audience, ended_on, " +
        "author_id, import_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"

internal fun HealthRow.values(): List<String?> =
    listOf(id, familyId, childId, kind, name, note, cream, creamWhen, audience, endedOn, authorId, importId)
