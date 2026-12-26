package com.alezenonos.nestbaby.importing

import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.EntryRow
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.instantOrNull
import com.alezenonos.nestbaby.logbook.toEntry
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * A new record of a file, [inFile], that is probably the same event as one already in the log, [here]. [id] is the
 * new record's. A bottle whose milk the file does not say has [saysMilk] false, and its milk means nothing.
 */
data class LikelyDouble(
    val id: String,
    val inFile: Entry,
    val here: Entry,
    val saysMilk: Boolean,
)

/** How far apart the same event may be logged in two apps. */
private val NEARLY = Duration.ofMinutes(15)

/**
 * The [fresh] records that look like one of those [here], newest first, with times on a phone in [zone]. Each record
 * here stands for one new record at most, the nearest in time, so two feeds close together stay two. [unsaid] has the
 * ids of the bottles that do not say which milk they held.
 */
fun likelyDoubles(
    fresh: List<EntryRow>,
    here: List<EntryRow>,
    context: LogContext,
    zone: ZoneId,
    unsaid: Set<String>,
): List<LikelyDouble> {
    val moments = here.mapNotNull { row -> instantOrNull(row.occurredAt)?.let { it to row } }.groupBy { it.second.type }
    val taken = mutableSetOf<String>()
    return fresh
        .flatMap { row -> near(row, moments[row.type].orEmpty()) }
        .sortedBy { it.gap }
        .mapNotNull { it.asDouble(context, zone, saysMilk = it.file.id !in unsaid) }
        .filter { double ->
            val ids = listOf(double.id, double.here.id)
            ids.none(taken::contains).also { free -> if (free) taken += ids }
        }.sortedByDescending { it.inFile.at }
}

private class Match(
    val file: EntryRow,
    val here: EntryRow,
    val gap: Duration,
) {
    fun asDouble(
        context: LogContext,
        zone: ZoneId,
        saysMilk: Boolean,
    ): LikelyDouble? {
        val inFile = file.toEntry(context, zone)
        val there = here.toEntry(context, zone)
        if (inFile == null || there == null) return null
        return LikelyDouble(file.id, inFile, there, saysMilk).takeIf { !saysMilk || inFile.mark == there.mark }
    }
}

private fun near(
    file: EntryRow,
    here: List<Pair<Instant, EntryRow>>,
): List<Match> {
    val at = instantOrNull(file.occurredAt) ?: return emptyList()
    return here.map { (then, row) -> Match(file, row, Duration.between(at, then).abs()) }.filter { it.gap <= NEARLY }
}

/**
 * What makes this another event than one of its kind logged at nearly the same time. Amounts and foods do not, as they
 * are typed twice.
 */
private val Entry.mark: Any?
    get() =
        when (this) {
            is Entry.Bottle -> milk
            is Entry.Breastfeed -> side
            is Entry.Nappy -> kind.isDirty
            is Entry.Medicine -> name.trim().lowercase()
            is Entry.Vaccine -> name.trim().lowercase()
            is Entry.Cream -> name.trim().lowercase()
            is Entry.Temperature -> tenths
            is Entry.Solids, is Entry.Growth -> null
        }
