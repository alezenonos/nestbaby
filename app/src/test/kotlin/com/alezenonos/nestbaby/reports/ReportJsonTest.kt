package com.alezenonos.nestbaby.reports

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class ReportJsonTest {
    private val writer = ReportWriter("key", PhoneFacts("0.4.0", "16", "Google", "Pixel 9"))
    private val at = Instant.parse("2027-01-14T07:31:00Z")
    private val nicosia = ZoneId.of("Asia/Nicosia")
    private val week =
        WeekCount(
            LocalDate.of(2027, 1, 11),
            entries = 60,
            used = setOf(Part.FEEDING, Part.COPY),
            left = mapOf(Part.GROWTH to 2),
        ).opened(LocalDate.of(2027, 1, 12))

    private fun crash(
        error: Throwable,
        closed: Boolean = true,
    ) = writer.crash("7f3a", error, closed, at)

    private fun facts(report: String) =
        Json
            .parseToJsonElement(report)
            .jsonObject
            .getValue("properties")
            .jsonObject

    private fun errors(report: String) = facts(report).getValue("\$exception_list").jsonArray.map { it.jsonObject }

    private fun frames(error: JsonObject) =
        error
            .getValue("stacktrace")
            .jsonObject
            .getValue("frames")
            .jsonArray

    private fun failureAt(vararg calls: StackTraceElement) =
        IllegalStateException().apply {
            stackTrace = arrayOf(*calls)
        }

    private val inApp = StackTraceElement("com.alezenonos.nestbaby.ui.GrowthScreensKt", "chart", "GrowthScreens.kt", 88)
    private val inLibrary = StackTraceElement("java.util.ArrayList", "get", "ArrayList.java", 427)

    @Test
    fun `a report holds its address, its number and its time`() {
        val event = Json.parseToJsonElement(crash(IllegalStateException())).jsonObject
        assertEquals(setOf("api_key", "event", "distinct_id", "timestamp", "properties"), event.keys)
        assertEquals("key", event.getValue("api_key").jsonPrimitive.content)
        assertEquals("7f3a", event.getValue("distinct_id").jsonPrimitive.content)
        assertEquals("2027-01-14T07:31:00Z", event.getValue("timestamp").jsonPrimitive.content)
    }

    @Test
    fun `a summary holds only what the design lists`() {
        val expected =
            """
            {"week":"2027-01-11","days_opened":"1 to 2","entries_saved":"more than 50",
            "used_feeding":true,"used_nappies":false,"used_growth":false,"used_memories":false,
            "used_reminders":false,"used_import":false,"used_save_a_copy":true,"used_invites":false,
            "unsaved_feeding":"none","unsaved_nappies":"none","unsaved_growth":"a few","unsaved_memories":"none",
            "sync_problems":"none","${'$'}app_version":"0.4.0",
            "${'$'}process_person_profile":false,"${'$'}geoip_disable":true}
            """
        assertEquals(Json.parseToJsonElement(expected), facts(writer.summary("7f3a", week)))
    }

    @Test
    fun `a summary's time is its Monday, not when the app was open`() {
        val event = Json.parseToJsonElement(writer.summary("7f3a", week)).jsonObject
        assertEquals("2027-01-11T00:00:00Z", event.getValue("timestamp").jsonPrimitive.content)
    }

    @Test
    fun `a crash report holds only what the design lists`() {
        val facts = facts(crash(failureAt(inApp)))
        val expected =
            setOf(
                "\$exception_list",
                "\$os_name",
                "\$os_version",
                "\$device_manufacturer",
                "\$device_model",
                "\$app_version",
                "\$process_person_profile",
                "\$geoip_disable",
            )
        assertEquals(expected, facts.keys)
        val error = errors(crash(failureAt(inApp))).single()
        assertEquals(setOf("type", "mechanism", "stacktrace"), error.keys)
        val frame = frames(error).single().jsonObject
        assertEquals(setOf("platform", "module", "function", "filename", "lineno", "in_app"), frame.keys)
    }

    @Test
    fun `the wording of an error never leaves the phone, nor its cause's`() {
        val report = crash(IllegalStateException("Mia 2.5 ml", IllegalArgumentException("Paracetamol")))
        assertFalse(report.contains("Mia"))
        assertFalse(report.contains("2.5"))
        assertFalse(report.contains("Paracetamol"))
        assertEquals(
            listOf("IllegalStateException", "IllegalArgumentException"),
            errors(report).map { it.getValue("type").jsonPrimitive.content },
        )
    }

    @Test
    fun `errors that cause each other still make a report that ends`() {
        val first = IllegalStateException()
        first.initCause(IllegalArgumentException(first))
        assertEquals(5, errors(crash(first)).size)
    }

    @Test
    fun `a long trace keeps the calls nearest the failure, which comes last`() {
        val calls = (1..60).map { StackTraceElement("Deep", "call", "Deep.kt", it) }
        val lines =
            frames(
                errors(crash(failureAt(*calls.toTypedArray()))).single(),
            ).map {
                it.jsonObject
                    .getValue("lineno")
                    .jsonPrimitive.content
            }
        assertEquals((50 downTo 1).map { it.toString() }, lines)
    }

    @Test
    fun `a call without a file or line leaves them out`() {
        val frame = frames(errors(crash(failureAt(StackTraceElement("Native", "call", null, -2)))).single()).single()
        assertEquals(setOf("platform", "module", "function", "in_app"), frame.jsonObject.keys)
    }

    @Test
    fun `line zero is kept`() {
        val frame = frames(errors(crash(failureAt(StackTraceElement("A", "b", "A.kt", 0)))).single()).single()
        assertEquals(
            "0",
            frame.jsonObject
                .getValue("lineno")
                .jsonPrimitive.content,
        )
    }

    @Test
    fun `a refused change is told by its code, and only by a real code`() {
        fun type(code: String) =
            errors(crash(SyncRefused(code)))
                .single()
                .getValue("type")
                .jsonPrimitive.content
        assertEquals("SyncRefused 23514", type("23514"))
        assertEquals("SyncRefused", type("a note about Mia"))
    }

    @Test
    fun `a parent reads a crash report in plain lines`() {
        val expected =
            listOf(
                "IllegalStateException",
                "GrowthScreens.kt, line 88",
                "The app closed",
                "14-01-2027 at 09:31",
                "NestBaby 0.4.0, Android 16",
                "Google Pixel 9",
            )
        assertEquals(expected, readable(crash(failureAt(inLibrary, inApp)), nicosia))
        assertEquals("The app carried on", readable(crash(failureAt(inApp), closed = false), nicosia)[2])
    }

    @Test
    fun `a failure outside our code shows its own place, and one without any shows none`() {
        assertEquals("ArrayList.java, line 427", readable(crash(failureAt(inLibrary)), nicosia)[1])
        assertEquals("Native", readable(crash(failureAt(StackTraceElement("Native", "call", null, -2))), nicosia)[1])
        assertEquals("The app closed", readable(crash(failureAt()), nicosia)[1])
    }

    @Test
    fun `a parent reads a summary in plain lines`() {
        val expected =
            listOf(
                "Week of 11-01-2027",
                "Days opened: 1 to 2",
                "Entries saved: more than 50",
                "Used: feeding, save a copy",
                "Forms left unsaved: growth (a few)",
                "Sync problems: none",
                "NestBaby 0.4.0",
            )
        assertEquals(expected, readable(writer.summary("7f3a", week), nicosia))
        val quiet = readable(writer.summary("7f3a", WeekCount.of(week.monday)), nicosia)
        assertEquals(listOf("Used: none", "Forms left unsaved: none"), quiet.slice(3..4))
    }
}
