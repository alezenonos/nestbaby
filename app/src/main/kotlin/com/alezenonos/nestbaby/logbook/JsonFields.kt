package com.alezenonos.nestbaby.logbook

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

// Typed reading and writing of the fields in a row's `details`. Reading a missing or wrong field throws.

private fun JsonObject.field(name: String): JsonPrimitive = requireNotNull(this[name]).jsonPrimitive

internal fun JsonObject.text(name: String): String = field(name).also { require(it.isString) }.content

internal fun JsonObject.int(name: String): Int = requireNotNull(field(name).intOrNull)

internal fun JsonObject.bool(name: String): Boolean = requireNotNull(field(name).booleanOrNull)

internal fun JsonObject.optional(name: String): String = this[name]?.let { text(name) }.orEmpty()

internal inline fun <reified T : Enum<T>> JsonObject.enumOrNull(key: String): T? = this[key]?.let { enumOf(text(key)) }

internal fun Enum<*>.word(): String = name.lowercase()

/** Saves [value] as its word, or nothing when there is none. */
internal fun JsonObjectBuilder.putWord(
    name: String,
    value: Enum<*>?,
) {
    if (value != null) put(name, value.word())
}

internal inline fun <reified T : Enum<T>> enumOf(word: String): T = enumValues<T>().first { it.word() == word }
