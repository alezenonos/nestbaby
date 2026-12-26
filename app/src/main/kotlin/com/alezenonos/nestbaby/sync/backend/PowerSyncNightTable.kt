package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.night.NightPlanRow
import com.alezenonos.nestbaby.night.NightRatingRow
import com.alezenonos.nestbaby.night.NightTable
import com.powersync.PowerSyncDatabase
import com.powersync.db.getString
import com.powersync.db.getStringOptional
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The phone's `night_plan` and `night_rating` in the synced database; every change is queued for upload. */
class PowerSyncNightTable(
    private val database: PowerSyncDatabase,
) : NightTable {
    override fun plan(childId: String): Flow<NightPlanRow?> =
        database
            .watch(
                "SELECT id, family_id, first_on, swap_at, first_step, then_step, handed_to, handed_at, author_id, " +
                    "ready, cot, since FROM night_plan WHERE id = ?",
                listOf(childId),
            ) { cursor ->
                NightPlanRow(
                    childId = cursor.getString("id"),
                    familyId = cursor.getString("family_id"),
                    firstOn = cursor.getStringOptional("first_on").orEmpty(),
                    swapAt = cursor.getStringOptional("swap_at"),
                    firstStep = cursor.getStringOptional("first_step").orEmpty(),
                    thenStep = cursor.getStringOptional("then_step").orEmpty(),
                    handedTo = cursor.getStringOptional("handed_to"),
                    handedAt = cursor.getStringOptional("handed_at"),
                    authorId = cursor.getStringOptional("author_id").orEmpty(),
                    ready = cursor.getStringOptional("ready"),
                    cot = cursor.getStringOptional("cot").orEmpty(),
                    since = cursor.getStringOptional("since"),
                )
            }.map { it.firstOrNull() }

    override suspend fun insertPlan(row: NightPlanRow) {
        database.execute(
            "INSERT INTO night_plan (id, family_id, first_on, swap_at, first_step, then_step, author_id, ready, " +
                "cot, since) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            with(row) {
                listOf(childId, familyId, firstOn, swapAt, firstStep, thenStep, authorId, ready, cot, since)
            },
        )
    }

    // Only the columns that changed are written, so the upload carries only those. Their names come from
    // the app's own list, never from what anyone typed.
    override suspend fun updatePlan(
        childId: String,
        changes: Map<String, String?>,
    ) {
        database.execute(
            "UPDATE night_plan SET ${changes.keys.joinToString { "$it = ?" }} WHERE id = ?",
            changes.values + childId,
        )
    }

    override suspend fun deletePlan(childId: String) {
        database.execute("DELETE FROM night_plan WHERE id = ?", listOf(childId))
    }

    override fun ratings(childId: String): Flow<List<NightRatingRow>> =
        database.watch(
            "SELECT id, family_id, child_id, night, effort, author_id FROM night_rating WHERE child_id = ?",
            listOf(childId),
        ) { cursor ->
            NightRatingRow(
                id = cursor.getString("id"),
                familyId = cursor.getString("family_id"),
                childId = cursor.getString("child_id"),
                night = cursor.getStringOptional("night").orEmpty(),
                effort = cursor.getStringOptional("effort").orEmpty(),
                authorId = cursor.getStringOptional("author_id").orEmpty(),
            )
        }

    override suspend fun saveRating(row: NightRatingRow) {
        database.writeTransaction { tx ->
            val find = "SELECT id FROM night_rating WHERE id = ?"
            val there = tx.getOptional(find, listOf(row.id)) { it.getString("id") }
            if (there == null) {
                tx.execute(
                    "INSERT INTO night_rating (id, family_id, child_id, night, effort, author_id) " +
                        "VALUES (?, ?, ?, ?, ?, ?)",
                    with(row) { listOf(id, familyId, childId, night, effort, authorId) },
                )
            } else {
                tx.execute("UPDATE night_rating SET effort = ? WHERE id = ?", listOf(row.effort, row.id))
            }
        }
    }
}
