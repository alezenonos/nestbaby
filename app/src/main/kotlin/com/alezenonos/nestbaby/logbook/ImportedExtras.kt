package com.alezenonos.nestbaby.logbook

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Where a row's details keep what an import read but no form shows. */
internal const val IMPORTED = "imported"

/** The field that keeps the user id of who logged a record brought back from this app's own copy. */
private const val LOGGED_BY = "by"

/** The [details] text with [extras] from an import kept under their own name; unchanged when there are none. */
internal fun withImported(
    details: String,
    extras: JsonObject,
): String {
    if (extras.isEmpty()) return details
    return JsonObject(Json.parseToJsonElement(details).jsonObject + (IMPORTED to extras)).toString()
}

/** The field that is the same for every entry one bottle in another app's file became. */
internal const val EVENT = "event"

/** What an import kept in this [details] text; empty when nothing, or when it cannot be read. */
internal fun importedExtras(details: String): JsonObject =
    runCatching { Json.parseToJsonElement(details).jsonObject[IMPORTED]?.jsonObject }.getOrNull()
        ?: JsonObject(emptyMap())

/**
 * The [details] text of a record brought back from a copy, logged by the member with [userId]; null takes
 * out one kept before. The id and never the name: guests get entries but no names, and a member who deletes
 * their account leaves no name behind.
 */
internal fun withLogger(
    details: String,
    userId: String?,
): String {
    val extras = importedExtras(details) - LOGGED_BY + listOfNotNull(userId?.let { LOGGED_BY to JsonPrimitive(it) })
    val plain = JsonObject(Json.parseToJsonElement(details).jsonObject - IMPORTED).toString()
    return withImported(plain, JsonObject(extras))
}

/** The user id of who logged a record brought back from this app's own copy, or null. */
internal fun importedLogger(details: String): String? = importedText(details, LOGGED_BY)

/** Which bottle of another app's file an imported one was part of; null when brought in before that was kept. */
internal fun importedEvent(details: String): String? = importedText(details, EVENT)

private fun importedText(
    details: String,
    field: String,
): String? = runCatching { importedExtras(details)[field]?.jsonPrimitive?.contentOrNull }.getOrNull()
