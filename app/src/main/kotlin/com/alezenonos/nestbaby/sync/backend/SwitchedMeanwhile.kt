package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.logbook.endedMeanwhile
import com.alezenonos.nestbaby.logbook.instantOrNull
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
 * Removes the new side from [phone] when [changes], queued together, switch breast on a feed that the other parent
 * stopped or switched while this phone was offline, and the new side is still being timed; whether it did. A stop
 * wins, and a feed already on its next side needs no other: either way this side would run with nobody feeding. A side
 * already stopped is a feed to keep.
 */
internal suspend fun SupabaseClient.removeSwitchedMeanwhile(
    changes: List<CrudEntry>,
    phone: PowerSyncDatabase,
): Boolean {
    val end = changes.singleOrNull { it.table == ENTRY && it.op == UpdateType.PATCH }
    val next = changes.singleOrNull { it.table == ENTRY && it.op == UpdateType.PUT }
    if (end == null || next == null) return false
    return endedByTheOther(end) && phone.removeRunning(next.id)
}

/**
 * Removes the side with [id] if it is still being timed; whether it did. Done in one step, after the server has
 * answered: a stop saved meanwhile keeps the side, and a later one finds nothing to stop, so no finished side is lost.
 */
private suspend fun PowerSyncDatabase.removeRunning(id: String): Boolean =
    writeTransaction { tx ->
        val details = tx.getOptional("SELECT details FROM entry WHERE id = ?", listOf(id)) { it.getString(DETAILS) }
        val running = details?.let(::isRunningSide) == true
        if (running) tx.execute("DELETE FROM entry WHERE id = ?", listOf(id))
        running
    }

/**
 * Whether the other parent ended the side that [end] ends too. An end at the very moment of [end] is this phone's own,
 * from an upload that was cut short before the new side was sent.
 */
private suspend fun SupabaseClient.endedByTheOther(end: CrudEntry): Boolean {
    val before = end.previousValues?.get(DETAILS)
    val after = end.opData?.get(DETAILS)
    if (before == null || after == null) return false
    val stored =
        from(ENTRY)
            .select(Columns.list(DETAILS, ENDED_AT)) { filter { eq("id", end.id) } }
            .decodeSingleOrNull<JsonObject>()
    val ended = instantOrNull(stored?.get(ENDED_AT)?.jsonPrimitive?.contentOrNull)
    return stored != null &&
        endedMeanwhile(stored[DETAILS].toString(), before, after) &&
        ended != instantOrNull(end.opData?.get(ENDED_AT))
}
