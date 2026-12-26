package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.logbook.mergedDetails
import com.alezenonos.nestbaby.sync.DailyLimit
import com.alezenonos.nestbaby.sync.RejectedChange
import com.alezenonos.nestbaby.sync.RejectedChanges
import com.alezenonos.nestbaby.sync.UploadFailure
import com.alezenonos.nestbaby.sync.UploadValues
import com.alezenonos.nestbaby.sync.sendDroppingRefused
import com.alezenonos.nestbaby.sync.untilAskingAgain
import com.alezenonos.nestbaby.sync.uploadGroups
import com.powersync.PowerSyncDatabase
import com.powersync.connector.supabase.SupabaseUploader
import com.powersync.db.crud.CrudEntry
import com.powersync.db.crud.CrudTransaction
import com.powersync.db.crud.UpdateType
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

/**
 * Uploads queued changes as the signed-in parent, so the backend's access rules apply. A change the
 * backend refuses for good is dropped and reported; anything else stays queued and is retried.
 * Dropping it lets the next download put the server's version back on the phone. A new row the
 * access rules refuse is first sent once more as a plain insert, which a member whose membership
 * has ended may still make for what they logged before it ended.
 *
 * An edit of an entry's details changes only the fields this phone changed, in the details as the server has
 * them by then, so it does not undo what the other parent changed while this phone was offline. A feed they
 * stopped or switched first is not switched again.
 *
 * An entry over a daily limit is asked about again after each [pause], and [reached] says which limit it is
 * until the server takes a change again or refuses it for good.
 */
class ReportingUploader(
    client: SupabaseClient,
    private val rejected: RejectedChanges,
    private val reached: MutableStateFlow<DailyLimit?>,
    private val pause: suspend () -> Unit = { untilAskingAgain(Instant::now) { delay(LOOK_AT_CLOCK_AFTER) } },
) : SupabaseUploader(client) {
    // An import is thousands of new rows in one transaction, so those go in groups rather than one request
    // each. A row already on the server is left as it is: a parent may have changed it since.
    override suspend fun uploadMutations(database: PowerSyncDatabase) {
        val tx = database.getNextCrudTransaction() ?: return
        if (tx.crud.none(::isImported)) {
            val switched = supabaseClient.removeSwitchedMeanwhile(tx.crud, database)
            if (switched) tx.complete(null) else super.uploadMutations(database)
            return
        }
        val refused = mutableListOf<RejectedChange>()
        for (group in uploadGroups(tx.crud, GROUP_SIZE) { row -> row.table.takeIf { row.op == UpdateType.PUT } }) {
            val dropped = sendDroppingRefused(group, ::refusalOf)
            refused += dropped.map { (row, code) -> RejectedChange(row.table, row.id, code) }
            // The server takes no record of an import it refused, so the rest need not be asked.
            if (refused.any { it.table == IMPORT_TABLE }) break
        }
        // One message for the parent, not one per row.
        (refused.firstOrNull { it.table == IMPORT_TABLE } ?: refused.firstOrNull())?.let(rejected::report)
        tx.complete(null)
    }

    private fun isImported(entry: CrudEntry): Boolean {
        val import = entry.opData?.jsonValues?.get("import_id")
        return entry.op == UpdateType.PUT && (entry.table == IMPORT_TABLE || (import != null && import != JsonNull))
    }

    /** Sends [group]; the error code if the server refused it for good. Throws when it should be retried. */
    private suspend fun refusalOf(group: List<CrudEntry>): String? =
        try {
            val first = group.first()
            if (first.op == UpdateType.PUT) {
                whenThereIsRoom(first) {
                    supabaseClient.from(first.table).upsert(group.map(::rowOf)) { ignoreDuplicates = true }
                }
            } else {
                uploadCrudEntry(first)
            }
            null
        } catch (refused: PostgrestRestException) {
            if (UploadFailure.of(refused.code, refused.statusCode) == UploadFailure.TEMPORARY) throw refused
            refused.code
        }

    private fun rowOf(entry: CrudEntry): JsonObject {
        val values = UploadValues.forServer(entry.table, entry.opData?.jsonValues ?: JsonObject(emptyMap()))
        return JsonObject(values + ("id" to JsonPrimitive(entry.id)))
    }

    override suspend fun uploadCrudEntry(entry: CrudEntry) = whenThereIsRoom(entry) { uploadOne(entry) }

    /** Runs [send], which uploads [change], again and again until the daily limit lets it through. */
    private suspend fun whenThereIsRoom(
        change: CrudEntry,
        send: suspend () -> Unit,
    ) {
        while (true) {
            try {
                send()
                reached.value = null
                return
            } catch (refused: PostgrestRestException) {
                if (refused.code != DailyLimit.CODE) {
                    val dropped = UploadFailure.of(refused.code, refused.statusCode) == UploadFailure.PERMANENT
                    if (dropped) reached.value = null
                    throw refused
                }
                reached.value = if (isImported(change)) DailyLimit.IMPORTED else DailyLimit.LOGGED
            }
            pause()
        }
    }

    // Same as the library's upload, except JSON columns are sent as JSON rather than as text.
    private suspend fun uploadOne(entry: CrudEntry) {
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
            UpdateType.PATCH -> if (!mergedIn(entry, values)) table.update(values) { filter { eq("id", entry.id) } }
            UpdateType.DELETE -> table.delete { filter { eq("id", entry.id) } }
        }
    }

    /**
     * Sends [values] with their details merged into those on the server; false when there is nothing to merge with
     * and they are to be sent as they are: the details did not change, or the server shows no such row, as when it
     * was deleted or the request went without a session.
     */
    private suspend fun mergedIn(
        entry: CrudEntry,
        values: JsonObject,
    ): Boolean {
        val before = entry.previousValues?.get(DETAILS)
        val after = entry.opData?.get(DETAILS)
        if (before == null || after == null) return false
        var seen: String? = null
        var sent: Boolean? = null
        while (sent == null) {
            val stored = supabaseClient.storedNow(entry)
            val version = stored?.get(UPDATED_AT)?.jsonPrimitive?.contentOrNull
            sent =
                when (version) {
                    // No row, or nothing was written though nobody else changed it: this person may not change it.
                    null, seen -> false
                    else -> {
                        val merged = mergedDetails(stored[DETAILS].toString(), before, after)
                        val changed = JsonObject(values + (DETAILS to Json.parseToJsonElement(merged)))
                        true.takeIf { supabaseClient.writtenOver(version, entry, changed) }
                    }
                }
            seen = version
        }
        return sent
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
        val refused = exception as? PostgrestRestException
        val code = refused?.code
        if (UploadFailure.of(code, refused?.statusCode) == UploadFailure.TEMPORARY) throw exception
        rejected.report(RejectedChange(table = entry.table, id = entry.id, errorCode = code.orEmpty()))
        tx.complete(null)
    }

    private companion object {
        const val IMPORT_TABLE = "import_batch"
        const val GROUP_SIZE = 500
        val LOOK_AT_CLOCK_AFTER = 20.seconds
    }
}

/** The details of [entry]'s row on the server and when it last changed; null when the server shows no such row. */
private suspend fun SupabaseClient.storedNow(entry: CrudEntry): JsonObject? =
    from(entry.table)
        .select(Columns.list(DETAILS, UPDATED_AT)) { filter { eq("id", entry.id) } }
        .decodeSingleOrNull()

/** Whether [changed] was written: only while the row is still of [version], as the other phone may upload too. */
private suspend fun SupabaseClient.writtenOver(
    version: String,
    entry: CrudEntry,
    changed: JsonObject,
): Boolean =
    from(entry.table)
        .update(changed) {
            select(Columns.list("id"))
            filter {
                eq("id", entry.id)
                eq(UPDATED_AT, version)
            }
        }.decodeList<JsonObject>()
        .isNotEmpty()

private const val UPDATED_AT = "updated_at"
