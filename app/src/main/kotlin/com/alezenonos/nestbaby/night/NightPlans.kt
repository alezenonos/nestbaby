package com.alezenonos.nestbaby.night

import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.logbook.FamilyWrites
import com.alezenonos.nestbaby.logbook.LogContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * The parents' night plan and how each night went, kept in the phone's database and synced to the other
 * parent. While [context] is null (nobody signed in, no family yet, or a guest) there is nothing, and a change
 * is kept until the family is known.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NightPlans(
    private val table: NightTable,
    context: Flow<LogContext?>,
    scope: CoroutineScope,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val writes = FamilyWrites(context, scope)

    /** The plan, or null while the parents have not made one. */
    val plan: StateFlow<NightPlan?> =
        writes.current
            .flatMapLatest { ctx -> ctx?.let { table.plan(it.childId) } ?: flowOf(null) }
            .map { it?.toPlan(zone()) }
            .stateIn(scope, SharingStarted.Eagerly, null)

    /** How each night went, by the day it began. */
    val ratings: StateFlow<Map<LocalDate, Effort>> =
        writes.current
            .flatMapLatest { ctx -> ctx?.let { table.ratings(it.childId) } ?: flowOf(emptyList()) }
            .map { rows -> rows.mapNotNull { it.toRating() }.toMap() }
            .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    /** Makes [new] the plan, writing only what differs from the one there is. */
    fun save(new: NightPlan) {
        val before = plan.value?.columns()
        if (before == null) {
            // One this version cannot read may be there: it gives way to what the parent just chose.
            writes.write {
                table.deletePlan(it.childId)
                table.insertPlan(new.toRow(it))
            }
        } else {
            change(new.columns().filter { (column, value) -> value != before[column] })
        }
    }

    /** Records that [parent] took over at [at], for the rest of that night. */
    fun handTo(
        parent: String,
        at: LocalDateTime,
    ) = change(mapOf("handed_to" to parent, "handed_at" to at.atZone(zone()).toInstant().toString()))

    /** Stops using the plan, on both phones. */
    fun stop() = writes.write { table.deletePlan(it.childId) }

    /** Keeps the family's one answer about [night]. */
    fun rate(
        night: LocalDate,
        effort: Effort,
    ) = writes.write {
        val id = ratingId(it.childId, night)
        table.saveRating(NightRatingRow(id, it.familyId, it.childId, night.toString(), effort.key, it.authorId))
    }

    private fun change(columns: Map<String, String?>) {
        if (columns.isNotEmpty()) writes.write { table.updatePlan(it.childId, columns) }
    }
}

/**
 * When the signed-in parent is off at night, for this phone's reminders; null without a plan. It says nothing
 * until the family is known and [table] has answered: a moment without turns, as when the app starts, would ring
 * every reminder they hold back. Signing out forgets them with the other reminder settings.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun offTurns(
    table: NightTable,
    contexts: Flow<LogContext?>,
    zone: () -> ZoneId = ZoneId::systemDefault,
): Flow<OffTurns?> =
    contexts
        .map { it as? FamilyView }
        .flatMapLatest { family ->
            if (family == null) {
                emptyFlow()
            } else {
                table.plan(family.childId).map { it?.toPlan(zone())?.offTurns(family.userId, family.parentIds) }
            }
        }
