package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.sync.RejectedChange
import com.alezenonos.nestbaby.sync.RejectedChanges
import com.alezenonos.nestbaby.sync.UploadFailure
import com.alezenonos.nestbaby.sync.UploadValues
import com.powersync.connector.supabase.SupabaseUploader
import com.powersync.db.crud.CrudEntry
import com.powersync.db.crud.CrudTransaction
import com.powersync.db.crud.UpdateType
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Uploads queued changes as the signed-in parent, so the backend's access rules apply. A change the
 * backend refuses for good is dropped and reported; anything else stays queued and is retried.
 * Dropping it lets the next download put the server's version back on the phone. A new row the
 * access rules refuse is first sent once more as a plain insert, which a member whose membership
 * has ended may still make for what they logged before it ended.
 */
class ReportingUploader(
    client: SupabaseClient,
    private val rejected: RejectedChanges,
) : SupabaseUploader(client) {
    // Same as the library's upload, except JSON columns are sent as JSON rather than as text.
    override suspend fun uploadCrudEntry(entry: CrudEntry) {
        val table = supabaseClient.from(entry.table)
        val values = UploadValues.forServer(entry.table, entry.opData?.jsonValues ?: JsonObject(emptyMap()))
        when (entry.op) {
            UpdateType.PUT -> {
                val row = JsonObject(values + ("id" to JsonPrimitive(entry.id)))
                try {
                    table.upsert(row)
                } catch (refused: PostgrestRestException) {
                    if (!UploadFailure.worthPlainInsert(refused.code)) throw refused
                    insertOnce(entry.table, row)
                }
            }
            UpdateType.PATCH -> table.update(values) { filter { eq("id", entry.id) } }
            UpdateType.DELETE -> table.delete { filter { eq("id", entry.id) } }
        }
    }

    private suspend fun insertOnce(
        table: String,
        row: JsonObject,
    ) {
        try {
            supabaseClient.from(table).insert(row)
        } catch (refused: PostgrestRestException) {
            if (!UploadFailure.alreadyStored(refused.code)) throw refused
        }
    }

    override suspend fun handleError(
        tx: CrudTransaction,
        entry: CrudEntry,
        exception: Exception,
        errorCode: String?,
    ) {
        // Only trust a code that came with this failure: the library's own errorCode can be left
        // over from an earlier response, which would drop a change after a mere network error.
        val code = (exception as? PostgrestRestException)?.code
        if (UploadFailure.of(code) == UploadFailure.TEMPORARY) throw exception
        rejected.report(RejectedChange(table = entry.table, id = entry.id, errorCode = code.orEmpty()))
        tx.complete(null)
    }
}
