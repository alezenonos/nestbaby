package com.alezenonos.nestbaby.logbook

import java.time.LocalDate

/**
 * A memory as the phone's database keeps it. [occurredOn] is the date as text (`2026-12-20`); [note] is
 * null or empty when there is none. [updatedBy], [createdAt] and [updatedAt] are set by the server; the
 * phone stamps [createdAt] and [updatedAt] when it writes a new memory, so it sorts before the server has seen it.
 * [importId] is the import that brought it in from another app, or null, and [photoNames] a JSON list of the
 * names its photos had there. [festive] is the key of its decoration, or null.
 */
data class MemoryRow(
    val id: String,
    val familyId: String,
    val childId: String,
    val title: String,
    val occurredOn: String,
    val note: String?,
    val authorId: String,
    val updatedBy: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val importId: String? = null,
    val photoNames: String? = null,
    val festive: String? = null,
)

/**
 * A change to one memory. A null title, date, note or festive touch means that column is unchanged and is not
 * written, so one parent's change does not overwrite the other parent's change to another column. An empty note or
 * touch clears it.
 */
data class MemoryEdit(
    val id: String,
    val title: String?,
    val occurredOn: String?,
    val note: String?,
    val updatedBy: String,
    val updatedAt: String,
    val festive: String? = null,
)

/** This memory as a new row of [context]'s family and child, written at [writtenAt]. */
fun Memory.toRow(
    context: LogContext,
    writtenAt: String,
): MemoryRow =
    MemoryRow(
        id = id,
        familyId = context.familyId,
        childId = context.childId,
        title = title,
        occurredOn = date.toString(),
        note = note,
        authorId = context.authorId,
        createdAt = writtenAt,
        updatedAt = writtenAt,
        festive = festive?.key,
    )

/** The memory this row holds; null if its date cannot be read. */
fun MemoryRow.toMemory(context: LogContext): Memory? {
    val date = runCatching { LocalDate.parse(occurredOn) }.getOrNull() ?: return null
    return Memory(
        title = title,
        date = date,
        by = if (importId == null) context.nameFor(authorId) else ANOTHER_APP,
        note = note.orEmpty(),
        id = id,
        changedBy = updatedBy?.takeIf { changedAfterCreation(createdAt, updatedAt) }?.let(context::nameFor),
        written = instantOrNull(createdAt),
        festive = Festive.of(festive),
    )
}
