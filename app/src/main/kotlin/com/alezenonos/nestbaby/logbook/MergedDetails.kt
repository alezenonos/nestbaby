package com.alezenonos.nestbaby.logbook

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** Fields that say one thing between them: a dose, a milk, what a nappy held. They change together. */
private val TOGETHER =
    listOf(setOf("amount", "unit"), setOf("milk", "brand", "variation"), setOf("kind", "texture", "colour"))

/**
 * The [stored] details text with only what one parent changed, from [before] to [after]; everything else, the other
 * parent's changes and what an import kept included, stays as it is stored. Fields that belong together are taken
 * together, so an amount never gets the other parent's unit. Without a [before] that can be read, every field of the
 * form counts as changed. When the two parents between them cleared every field, as with a growth entry's weight and
 * length, the form is kept as [after] has it: an entry with nothing in it cannot be read, and would leave the log.
 */
internal fun mergedDetails(
    stored: String,
    before: String?,
    after: String,
): String {
    val (here, new) = fieldsOf(stored) to fieldsOf(after)
    if (here == null || new == null) return if (here == null) after else stored
    val old = before?.let(::fieldsOf) ?: (here - IMPORTED)
    val changed = (old.keys + new.keys).filterTo(mutableSetOf()) { old[it] != new[it] }
    changed += TOGETHER.filter { it.any(changed::contains) }.flatten()
    val merged = here - changed + new.filterKeys(changed::contains)
    return JsonObject(if ((merged - IMPORTED).isEmpty()) merged + new else merged).toString()
}

/** Whether a breastfeed that was running in [before] and is ended by [after] has already been ended in [stored]. */
internal fun endedMeanwhile(
    stored: String,
    before: String,
    after: String,
): Boolean = isRunningSide(before) && listOf(stored, after).all { MINUTES in fieldsOf(it).orEmpty() }

/** Whether these [details] of a breastfeed are of a side still being timed: it has no minutes yet. */
internal fun isRunningSide(details: String): Boolean = fieldsOf(details)?.let { MINUTES !in it } == true

private const val MINUTES = "minutes"

private fun fieldsOf(text: String) = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()
