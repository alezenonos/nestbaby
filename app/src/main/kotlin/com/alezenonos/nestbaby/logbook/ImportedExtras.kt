package com.alezenonos.nestbaby.logbook

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** Where a row's details keep what an import read but no form shows. */
private const val IMPORTED = "imported"

/** The [details] text with [extras] from an import kept under their own name; unchanged when there are none. */
internal fun withImported(
    details: String,
    extras: JsonObject,
): String {
    if (extras.isEmpty()) return details
    return JsonObject(Json.parseToJsonElement(details).jsonObject + (IMPORTED to extras)).toString()
}

/** What an import kept in this [details] text; empty when nothing, or when it cannot be read. */
internal fun importedExtras(details: String): JsonObject =
    runCatching { Json.parseToJsonElement(details).jsonObject[IMPORTED]?.jsonObject }.getOrNull()
        ?: JsonObject(emptyMap())
