package com.alezenonos.nestbaby.logbook

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder

/**
 * An entry as the phone's database keeps it. Times are text as the database stores them: [occurredAt]
 * is one moment in UTC, [timeZone] the zone of the phone that logged or last edited it; [endedAt], when
 * there is one, is a moment too: when a timed breastfeed side was stopped. [updatedBy],
 * [createdAt] and [updatedAt] are set by the server and are null until it has seen the entry. [importId]
 * is the import that brought it in from another app, or null.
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
    val endedAt: String? = null,
    val importId: String? = null,
)

/**
 * This entry as a row of [context]'s family and child, its time read on a phone in [zone] at [now]: that tells which
 * of the two is meant when the clock shows a time twice (see [momentBy]). [began] is its start when that is known.
 */
fun Entry.toRow(
    context: LogContext,
    zone: ZoneId,
    now: Instant = Instant.MIN,
    began: Instant = at.momentBy(now, zone),
): EntryRow =
    EntryRow(
        id = id,
        familyId = context.familyId,
        childId = context.childId,
        type = typeName(),
        occurredAt = began.toString(),
        timeZone = zone.id,
        details = details().toString(),
        authorId = context.authorId,
        endedAt = (this as? Entry.Breastfeed)?.run { ended?.endOf(began, minutes ?: 0, zone)?.toString() },
    )

/** The entry this row holds, its time shown on a phone in [zone]; null if the row cannot be read. */
fun EntryRow.toEntry(
    context: LogContext,
    zone: ZoneId,
): Entry? {
    val at = instantOrNull(occurredAt)?.let { LocalDateTime.ofInstant(it, zone) }
    val fields = runCatching { Json.parseToJsonElement(details).jsonObject }.getOrNull()
    if (at == null || fields == null) return null
    val by = if (importId == null) context.nameFor(authorId) else context.loggerOf(details)
    val changedBy = updatedBy?.takeIf { changedAfterCreation(createdAt, updatedAt) }?.let(context::nameFor)
    val ended = instantOrNull(endedAt)?.let { LocalDateTime.ofInstant(it, zone) }
    return runCatching { fields.toEntryOrNull(type, Stamp(id, at, by, changedBy, ended)) }.getOrNull().let {
        when (it) {
            is Entry.Breastfeed -> it.copy(imported = importId != null)
            // One logged here that came back from a saved copy names its logger.
            is Entry.Bottle -> {
                val imported = importId != null && importedLogger(details) == null
                it.copy(imported = imported, event = importedEvent(details).takeIf { imported })
            }
            else -> it
        }
    }
}

/**
 * Who logged a record that was brought in with these [details]. Never [YOU]: the record belongs to the parent
 * who brought it in, and the server lets a guest change only their own.
 */
internal fun LogContext.loggerOf(details: String): String = importedLogger(details)?.let(::nameOf) ?: ANOTHER_APP

/** "You" for the signed-in parent, otherwise the family member's name. */
internal fun LogContext.nameFor(userId: String) = if (userId == authorId) YOU else nameOf(userId)

/** Whether a row was changed after the server first saved it, so who changed it is worth showing. */
internal fun changedAfterCreation(
    createdAt: String?,
    updatedAt: String?,
): Boolean {
    val created = instantOrNull(createdAt)
    val updated = instantOrNull(updatedAt)
    return created != null && updated != null && updated.isAfter(created)
}

// The database may hand back a moment written with a space between date and time, and an offset such
// as `+00` or `+00:00`, as Postgres writes it.
internal fun instantOrNull(text: String?): Instant? =
    text?.let { runCatching { OffsetDateTime.parse(it.replace(' ', 'T'), MOMENT).toInstant() }.getOrNull() }

private val MOMENT: DateTimeFormatter =
    DateTimeFormatterBuilder()
        .append(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        .appendPattern("[XXX][X]")
        .toFormatter()

/** Whether two details texts hold the same fields and values, whatever their order or spacing. */
internal fun sameJson(
    a: String,
    b: String,
): Boolean = runCatching { Json.parseToJsonElement(a) == Json.parseToJsonElement(b) }.getOrDefault(false)
