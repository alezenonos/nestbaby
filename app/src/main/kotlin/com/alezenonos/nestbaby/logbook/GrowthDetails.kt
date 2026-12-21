package com.alezenonos.nestbaby.logbook

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

private const val GRAMS = "grams"
private const val LENGTH = "length_mm"
private const val HEAD = "head_mm"

/** Writes [entry]'s measurements into its details, leaving out what was not measured. */
internal fun JsonObjectBuilder.putMeasured(entry: Entry.Growth) {
    entry.grams?.let { put(GRAMS, it) }
    entry.lengthMm?.let { put(LENGTH, it) }
    entry.headMm?.let { put(HEAD, it) }
}

/** Builds the growth entry; throws when a measurement is no number or none is there. */
internal fun JsonObject.toGrowth(s: Stamp): Entry.Growth {
    val (grams, length, head) = listOf(GRAMS, LENGTH, HEAD).map { this[it]?.jsonPrimitive?.int }
    return Entry.Growth(s.at, s.by, grams, length, head, s.id, s.changedBy)
}
