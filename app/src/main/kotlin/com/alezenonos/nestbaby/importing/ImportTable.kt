package com.alezenonos.nestbaby.importing

import com.alezenonos.nestbaby.logbook.EntryRow
import kotlinx.coroutines.flow.Flow

/**
 * One import into a family. Its records are left out of the log while [undoneAt] is set. [records] is
 * how many of its entries, memories, allergies and conditions are on this phone.
 */
data class ImportBatch(
    val id: String,
    val familyId: String,
    val createdBy: String,
    val createdAt: String,
    val undoneAt: String? = null,
    val records: Int = 0,
)

/** What saving an import writes: a new [batch] with its [rows], if any, and undone imports to [bringBack]. */
data class ImportChanges(
    val batch: ImportBatch?,
    val rows: ImportedRows,
    val bringBack: Set<String>,
)

/** The phone's record of imports, as [ImportFlow] needs it. */
interface ImportTable {
    /** The family's imports, newest first, again after each change. */
    fun batches(familyId: String): Flow<List<ImportBatch>>

    /**
     * The id of every entry, memory, allergy and condition of the family on this phone, hidden ones too,
     * each with the import it belongs to if that import is undone, else null.
     */
    suspend fun known(familyId: String): Map<String, String?>

    /** The entries the log shows for the baby [childId]: those of an undone import are not among them. */
    suspend fun logged(
        familyId: String,
        childId: String,
    ): List<EntryRow>

    /** Saves all of [changes], or none of them. */
    suspend fun save(changes: ImportChanges)

    /** Undoes the import as of [undoneAt], or brings it back with null. */
    suspend fun setUndone(
        importId: String,
        undoneAt: String?,
    )
}
