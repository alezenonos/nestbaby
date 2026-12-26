package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.photos.PhotoRow
import com.alezenonos.nestbaby.photos.PhotoTable
import com.powersync.PowerSyncDatabase
import com.powersync.db.getString
import com.powersync.db.getStringOptional
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** The phone's `photo` table in the synced database; every change here is queued for upload. */
class PowerSyncPhotoTable(
    private val database: PowerSyncDatabase,
) : PhotoTable {
    override fun rows(familyId: String): Flow<List<PhotoRow>> =
        database.watch(
            "SELECT id, family_id, memory_id, entry_id, key_id, locked_key, author_id, created_at, " +
                "source_name, delivered_at FROM photo WHERE family_id = ?",
            listOf(familyId),
        ) { cursor ->
            PhotoRow(
                id = cursor.getString("id"),
                familyId = cursor.getString("family_id"),
                memoryId = cursor.getStringOptional("memory_id"),
                keyId = cursor.getStringOptional("key_id").orEmpty(),
                lockedKey = cursor.getStringOptional("locked_key").orEmpty(),
                authorId = cursor.getStringOptional("author_id").orEmpty(),
                createdAt = cursor.getStringOptional("created_at").orEmpty(),
                sourceName = cursor.getStringOptional("source_name"),
                deliveredAt = cursor.getStringOptional("delivered_at"),
                entryId = cursor.getStringOptional("entry_id"),
            )
        }

    override suspend fun ids(): Set<String> = database.getAll("SELECT id FROM photo") { it.getString("id") }.toSet()

    // One query, so that a phone being cleared at that moment never looks like a family without photos.
    override suspend fun idsWhileIn(familyId: String): Set<String>? =
        database
            .getAll(
                "SELECT photo.id AS id FROM family LEFT JOIN photo WHERE family.id = ?",
                listOf(familyId),
            ) { it.getStringOptional("id").orEmpty() }
            .takeIf { it.isNotEmpty() }
            ?.filterNot { it.isEmpty() }
            ?.toSet()

    override suspend fun unsentIds(): Set<String> =
        database
            .getAll(
                "SELECT json_extract(data, '$.id') AS id FROM ps_crud WHERE json_extract(data, '$.type') = 'photo'",
            ) { it.getString("id") }
            .toSet()

    override suspend fun awaitMemory(memoryId: String): Boolean = awaitOne("memory", memoryId)

    override suspend fun awaitEntry(entryId: String): Boolean = awaitOne("entry", entryId)

    // The memory or entry is saved in the background just before its photos.
    private suspend fun awaitOne(
        table: String,
        id: String,
    ): Boolean =
        withTimeoutOrNull(RECORD_WAIT) {
            database
                .watch("SELECT count(*) FROM $table WHERE id = ?", listOf(id)) { it.getLong(0) ?: 0 }
                .first { it.single() > 0 }
        } != null

    override suspend fun insert(row: PhotoRow) {
        database.execute(
            "INSERT INTO photo (id, family_id, memory_id, key_id, locked_key, author_id, created_at, " +
                "source_name, entry_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
            with(row) { listOf(id, familyId, memoryId, keyId, lockedKey, authorId, createdAt, sourceName, entryId) },
        )
    }

    override suspend fun delete(id: String) {
        database.execute("DELETE FROM photo WHERE id = ?", listOf(id))
    }

    private companion object {
        val RECORD_WAIT = 30.seconds
    }
}
