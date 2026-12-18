package com.alezenonos.nestbaby.logbook

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * An entry as the phone's database keeps it. Times are text as the database stores them: [occurredAt]
 * is one moment in UTC, [timeZone] the zone of the phone that logged or last edited it. [updatedBy],
 * [createdAt] and [updatedAt] are set by the server and are null until it has seen the entry.
 */
data class EntryRow(
    val id: String,
    val familyId: String,
    val childId: String,
    val type: String,
    val occurredAt: String,
    val timeZone: String,
    val details: String,
    val authorId: String,
    val updatedBy: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

/** This entry as a row of [context]'s family and child, its time read on a phone in [zone]. */
fun Entry.toRow(
    context: LogContext,
    zone: ZoneId,
): EntryRow =
    EntryRow(
        id = id,
        familyId = context.familyId,
        childId = context.childId,
        type = typeName(),
        occurredAt = at.atZone(zone).toInstant().toString(),
        timeZone = zone.id,
        details = details().toString(),
        authorId = context.authorId,
    )

/** The entry this row holds, its time shown on a phone in [zone]; null if the row cannot be read. */
fun EntryRow.toEntry(
    context: LogContext,
    zone: ZoneId,
): Entry? {
    val at = instantOrNull(occurredAt)?.let { LocalDateTime.ofInstant(it, zone) }
    val fields = runCatching { Json.parseToJsonElement(details).jsonObject }.getOrNull()
    if (at == null || fields == null) return null
    val by = context.nameFor(authorId)
    val changedBy = updatedBy?.takeIf { changedAfterCreation() }?.let(context::nameFor)
    return runCatching { fields.toEntryOrNull(type, Stamp(id, at, by, changedBy)) }.getOrNull()
}

private fun LogContext.nameFor(userId: String) = if (userId == authorId) YOU else nameOf(userId)

private fun EntryRow.changedAfterCreation(): Boolean {
    val created = instantOrNull(createdAt)
    val updated = instantOrNull(updatedAt)
    return created != null && updated != null && updated.isAfter(created)
}

private fun instantOrNull(text: String?): Instant? = text?.let { runCatching { Instant.parse(it) }.getOrNull() }
