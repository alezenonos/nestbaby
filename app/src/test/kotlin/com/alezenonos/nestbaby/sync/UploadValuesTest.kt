package com.alezenonos.nestbaby.sync

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class UploadValuesTest {
    private val local =
        buildJsonObject {
            put("type", "bottle")
            put("details", """{"amount_ml":120,"milk":"formula"}""")
        }

    @Test
    fun `sends a json column as an object, not as text`() {
        val sent = UploadValues.forServer("entry", local)
        val expected =
            buildJsonObject {
                put("amount_ml", 120)
                put("milk", "formula")
            }
        assertEquals(expected, sent["details"])
    }

    @Test
    fun `leaves other columns as they are`() {
        assertEquals(JsonPrimitive("bottle"), UploadValues.forServer("entry", local)["type"])
    }

    @Test
    fun `leaves a table without json columns untouched`() {
        val memory = buildJsonObject { put("note", """{"not":"json column"}""") }
        assertEquals(memory, UploadValues.forServer("memory", memory))
    }

    @Test
    fun `keeps a cleared json column as null`() {
        val cleared = JsonObject(mapOf("details" to JsonNull))
        assertEquals(cleared, UploadValues.forServer("entry", cleared))
    }

    @Test
    fun `leaves out a json column the change did not touch`() {
        val patch = buildJsonObject { put("type", "nappy") }
        assertEquals(patch, UploadValues.forServer("entry", patch))
    }
}
