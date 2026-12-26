package com.alezenonos.nestbaby.night

import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.instantOrNull
import com.alezenonos.nestbaby.reminders.within
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * A night plan as the phone's database keeps it, under its baby's id. [swapAt] is a time as text, and
 * [handedAt] one moment in UTC. [ready] is null for a plan that is the parents' own, and [since] is a day.
 */
data class NightPlanRow(
    val childId: String,
    val familyId: String,
    val firstOn: String,
    val swapAt: String?,
    val firstStep: String,
    val thenStep: String,
    val handedTo: String?,
    val handedAt: String?,
    val authorId: String,
    val ready: String?,
    val cot: String,
    val since: String?,
)

/** How one night went, as the phone's database keeps it; [night] is the day it began. */
data class NightRatingRow(
    val id: String,
    val familyId: String,
    val childId: String,
    val night: String,
    val effort: String,
    val authorId: String,
)

/** The phone's tables of the night plan and the answers about each night, as the app needs them. */
interface NightTable {
    /** The plan of [childId], again after each change; null while there is none. */
    fun plan(childId: String): Flow<NightPlanRow?>

    suspend fun insertPlan(row: NightPlanRow)

    /** Writes [changes], a new value for each column named, over the plan of [childId]. */
    suspend fun updatePlan(
        childId: String,
        changes: Map<String, String?>,
    )

    suspend fun deletePlan(childId: String)

    /** Every answer about [childId]'s nights, again after each change. */
    fun ratings(childId: String): Flow<List<NightRatingRow>>

    /** Adds [row], or changes the answer that is there already. */
    suspend fun saveRating(row: NightRatingRow)
}

/** This plan as a new row of [context]'s baby. A swap is written on its own, never with the plan. */
internal fun NightPlan.toRow(context: LogContext): NightPlanRow =
    NightPlanRow(
        childId = context.childId,
        familyId = context.familyId,
        firstOn = firstOn,
        swapAt = swapAt?.toString(),
        firstStep = firstStep.key,
        thenStep = thenStep.key,
        handedTo = null,
        handedAt = null,
        authorId = context.authorId,
        ready = ready?.key,
        cot = cot.key,
        since = since?.toString(),
    )

/** The plan this row holds, its swap read on a phone in [zone]; null if this version cannot read it. */
internal fun NightPlanRow.toPlan(zone: ZoneId): NightPlan? {
    val first = Soothe.entries.find { it.key == firstStep }
    val then = Soothe.entries.find { it.key == thenStep }
    val swap = swapAt?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
    val swapsAtNight = swapAt == null || swap != null && (swap == LAST_SWAP || swap.within(FIRST_SWAP, LAST_SWAP))
    val made = ReadyPlan.entries.find { it.key == ready }
    val day = since?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val known = made?.key == ready && day?.toString() == since && swapsAtNight
    val place = Cot.entries.find { it.key == cot }.takeIf { known }
    if (first == null || then == null || place == null) return null
    val handed = instantOrNull(handedAt)?.let { LocalDateTime.ofInstant(it, zone) }
    return NightPlan(firstOn, swap, first, then, handedTo, handed, made, place, day)
}

/** What setting the plan up may change, by the column it is in. */
internal fun NightPlan.columns(): Map<String, String?> =
    mapOf(
        "first_on" to firstOn,
        "swap_at" to swapAt?.toString(),
        "first_step" to firstStep.key,
        "then_step" to thenStep.key,
        "ready" to ready?.key,
        "cot" to cot.key,
        "since" to since?.toString(),
    )

/** The night and its answer, or null if this version cannot read them. */
internal fun NightRatingRow.toRating(): Pair<LocalDate, Effort>? {
    val day = runCatching { LocalDate.parse(night) }.getOrNull()
    val known = Effort.entries.find { it.key == effort }
    return if (day == null || known == null) null else day to known
}
