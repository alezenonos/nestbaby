package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.sync.RejectedChange
import com.alezenonos.nestbaby.sync.RejectedChanges
import com.alezenonos.nestbaby.sync.UploadFailure
import com.powersync.connector.supabase.SupabaseUploader
import com.powersync.db.crud.CrudEntry
import com.powersync.db.crud.CrudTransaction
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.exception.PostgrestRestException

/**
 * Uploads queued changes as the signed-in parent, so the backend's access rules apply. A change the
 * backend refuses for good is dropped and reported; anything else stays queued and is retried.
 * Dropping it lets the next download put the server's version back on the phone.
 */
class ReportingUploader(
    client: SupabaseClient,
    private val rejected: RejectedChanges,
) : SupabaseUploader(client) {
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
