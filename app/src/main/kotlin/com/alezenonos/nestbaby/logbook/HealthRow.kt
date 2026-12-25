package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** The audience of an item that guests see too; anything else is for the parents only. */
internal const val EVERYONE = "everyone"
private const val PARENTS = "parents"

/**
 * An allergy or condition as the phone's database keeps it. [endedOn] is the date as text (`2026-12-20`).
 * [importId] is the import that brought it back from a saved copy, or null.
 */
data class HealthRow(
    val id: String,
    val familyId: String,
    val childId: String,
    val kind: String,
    val name: String,
    val note: String? = null,
    val cream: String? = null,
    val creamWhen: String? = null,
    val audience: String,
    val endedOn: String? = null,
    val authorId: String,
    val importId: String? = null,
)

/** The phone's table of the health profile, as the app needs it. */
interface HealthTable {
    /** Every row of [childId] in [familyId], again after each change. */
    fun rows(
        familyId: String,
        childId: String,
    ): Flow<List<HealthRow>>

    suspend fun insert(row: HealthRow)

    /** Writes [changes], a new value for each column named, over the row [id]. */
    suspend fun update(
        id: String,
        changes: Map<String, String?>,
    )

    suspend fun delete(id: String)
}

/** This item as a new row of [context]'s family and child. */
fun HealthItem.toRow(context: LogContext): HealthRow =
    HealthRow(
        id = id,
        familyId = context.familyId,
        childId = context.childId,
        kind = kind.key,
        name = name,
        note = note,
        cream = cream,
        creamWhen = creamWhen,
        audience = audience,
        endedOn = endedOn?.toString(),
        authorId = context.authorId,
    )

/** The item this row holds; null if this version does not know its kind or cannot read its date. */
fun HealthRow.toItem(): HealthItem? {
    val known = HealthKind.entries.firstOrNull { it.key == kind }
    val ended = endedOn?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    // An unreadable date must not make a past condition a current one.
    if (known == null || (endedOn != null && ended == null)) return null
    return HealthItem(
        kind = known,
        name = name,
        note = note.orEmpty(),
        cream = cream.orEmpty(),
        creamWhen = creamWhen.orEmpty(),
        shared = audience == EVERYONE,
        endedOn = ended,
        id = id,
    )
}

/** Whether this row, from a saved copy, is one the app can read and the server would take. */
internal fun HealthRow.canBeSaved(): Boolean =
    toItem()?.canSave == true &&
        audience in setOf(EVERYONE, PARENTS) &&
        name.length <= HEALTH_NAME_LIMIT &&
        note.orEmpty().length <= HEALTH_NOTE_LIMIT &&
        cream.orEmpty().length <= CREAM_LIMIT &&
        creamWhen.orEmpty().length <= CREAM_WHEN_LIMIT

/** What an edit may change, by the column it is in. */
internal fun HealthItem.columns(): Map<String, String?> =
    mapOf(
        "name" to name,
        "note" to note,
        "cream" to cream,
        "cream_when" to creamWhen,
        "audience" to audience,
        "ended_on" to endedOn?.toString(),
    )

private val HealthItem.audience get() = if (shared) EVERYONE else PARENTS
