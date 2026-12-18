package com.alezenonos.nestbaby.sync

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Turns a change's values, as the phone stores them, into what the server expects. The phone keeps
 * JSON columns as text; sent as text, the server would store a JSON string instead of an object.
 */
object UploadValues {
    fun forServer(
        table: String,
        values: JsonObject,
    ): JsonObject {
        val jsonColumns =
            SyncedTables.all
                .firstOrNull { it.name == table }
                ?.jsonColumns
                .orEmpty()
        return JsonObject(
            values.mapValues { (column, value) ->
                if (column in jsonColumns && value is JsonPrimitive && value.isString) {
                    Json.parseToJsonElement(value.content)
                } else {
                    value
                }
            },
        )
    }
}
