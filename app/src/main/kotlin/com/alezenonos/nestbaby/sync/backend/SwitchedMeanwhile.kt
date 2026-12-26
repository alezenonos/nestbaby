package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.logbook.endedMeanwhile
import com.alezenonos.nestbaby.logbook.isRunningSide
import com.powersync.PowerSyncDatabase
import com.powersync.db.crud.CrudEntry
import com.powersync.db.crud.UpdateType
import com.powersync.db.getString
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

private const val ENTRY = "entry"
private const val ENDED_AT = "ended_at"

/**
 * Whether [changes], queued together, switch breast on a feed that the other parent switched while this phone was
 * offline, and both new sides are still being timed: the feed is on its next side already, so saving this one too would
 * leave it running with nobody feeding. A side [phone] has stopped since is a feed to keep.
 */
internal suspend fun SupabaseClient.switchedMeanwhile(
    changes: List<CrudEntry>,
    phone: PowerSyncDatabase,
): Boolean {
    val end = changes.singleOrNull { it.table == ENTRY && it.op == UpdateType.PATCH }
    val next = changes.singleOrNull { it.table == ENTRY && it.op == UpdateType.PUT }
    if (end == null || next == null || !phone.stillTimes(next.id)) return false
    val since = endByTheOther(end)
    return since != null && anotherRunsSince(since, next)
}

private suspend fun PowerSyncDatabase.stillTimes(id: String): Boolean =
    getOptional("SELECT details FROM entry WHERE id = ?", listOf(id)) { it.getString(DETAILS) }
        ?.let(::isRunningSide) == true

/** When the other parent ended the side that [end] ends too; null when they did not. */
private suspend fun SupabaseClient.endByTheOther(end: CrudEntry): String? {
    val before = end.previousValues?.get(DETAILS)
    val after = end.opData?.get(DETAILS)
    if (before == null || after == null) return null
    return from(ENTRY)
        .select(Columns.list(DETAILS, ENDED_AT)) { filter { eq("id", end.id) } }
        .decodeSingleOrNull<JsonObject>()
        ?.takeIf { endedMeanwhile(it[DETAILS].toString(), before, after) }
        ?.get(ENDED_AT)
        ?.jsonPrimitive
        ?.contentOrNull
}

/** Whether another side than [next] of the same baby began at [since], where a switch begins one, and still runs. */
private suspend fun SupabaseClient.anotherRunsSince(
    since: String,
    next: CrudEntry,
): Boolean =
    from(ENTRY)
        .select(Columns.list(DETAILS)) {
            filter {
                eq("child_id", next.opData?.get("child_id").orEmpty())
                eq("type", "breastfeed")
                eq("occurred_at", since)
                neq("id", next.id)
            }
        }.decodeList<JsonObject>()
        .any { isRunningSide(it[DETAILS].toString()) }
