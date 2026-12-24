package com.alezenonos.nestbaby.reports

import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.logbook.timeText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** The phone and app a report comes from. */
data class PhoneFacts(
    val app: String,
    val android: String,
    val maker: String,
    val model: String,
)

/** A change the server refused, told by its [code] (a database error code, never what was in the change). */
class SyncRefused(
    val code: String,
) : Exception()

private const val SUMMARY = "weekly_summary"
private const val CRASH = "\$exception"
private const val APP_PACKAGE = "com.alezenonos.nestbaby"
private const val MOST_CAUSES = 5
private const val MOST_FRAMES = 50
private val ERROR_CODE = Regex("[0-9A-Z]{5}")

/**
 * Writes the two reports, holding exactly what the design lists ("What is sent"). Nothing is added to them
 * later: what this writes is what leaves the phone. [key] is the reports service's public project key.
 */
class ReportWriter(
    private val key: String,
    private val phone: PhoneFacts,
) {
    /** The usage summary of [week]. Its time is the week's Monday, so it does not tell when the app was open. */
    fun summary(
        number: String,
        week: WeekCount,
    ): String =
        event(SUMMARY, number, "${week.monday}T00:00:00Z") {
            put("week", week.monday.toString())
            put("days_opened", week.daysText)
            put("entries_saved", week.entriesText)
            Part.entries.forEach { put("used_${it.key}", it in week.used) }
            FORM_PARTS.forEach { put("unsaved_${it.key}", week.leftText(it)) }
            put("sync_problems", week.problemsText)
        }

    /**
     * The report of [error] at [at]: its type and where in the code, with those of its causes. Never its
     * wording, which can quote what a parent typed. [closed] says whether the app closed.
     */
    fun crash(
        number: String,
        error: Throwable,
        closed: Boolean,
        at: Instant,
    ): String =
        event(CRASH, number, at.toString()) {
            put("\$exception_list", buildJsonArray { causes(error).forEach { add(describe(it, closed)) } })
            put("\$os_name", "Android")
            put("\$os_version", phone.android)
            put("\$device_manufacturer", phone.maker)
            put("\$device_model", phone.model)
        }

    private fun event(
        name: String,
        number: String,
        time: String,
        properties: JsonObjectBuilder.() -> Unit,
    ): String =
        buildJsonObject {
            put("api_key", key)
            put("event", name)
            put("distinct_id", number)
            put("timestamp", time)
            put(
                "properties",
                buildJsonObject {
                    properties()
                    put("\$app_version", phone.app)
                    // Asks the service to keep no profile and not to guess a place from the internet address.
                    put("\$process_person_profile", false)
                    put("\$geoip_disable", true)
                },
            )
        }.toString()
}

/** [error] and what caused it, ending even when errors cause each other in a loop. */
private fun causes(error: Throwable): List<Throwable> = generateSequence(error) { it.cause }.take(MOST_CAUSES).toList()

private fun describe(
    error: Throwable,
    closed: Boolean,
): JsonObject =
    buildJsonObject {
        put("type", typeOf(error))
        put(
            "mechanism",
            buildJsonObject {
                put("handled", !closed)
                put("synthetic", false)
            },
        )
        put(
            "stacktrace",
            buildJsonObject {
                put("type", "raw")
                // The service reads frames from the outermost call to the failure.
                put(
                    "frames",
                    JsonArray(
                        error.stackTrace
                            .take(MOST_FRAMES)
                            .reversed()
                            .map(::frame),
                    ),
                )
            },
        )
    }

private fun typeOf(error: Throwable): String {
    val name = error.javaClass.name.substringAfterLast('.')
    val code = (error as? SyncRefused)?.code?.takeIf(ERROR_CODE::matches) ?: return name
    return "$name $code"
}

private fun frame(call: StackTraceElement): JsonObject =
    buildJsonObject {
        put("platform", "java")
        put("module", call.className)
        put("function", call.methodName)
        call.fileName?.let { put("filename", it) }
        if (call.lineNumber >= 0) put("lineno", call.lineNumber)
        put("in_app", call.className.startsWith(APP_PACKAGE))
    }

/** A sent [report] in plain lines, for the parent to read; a crash's time is on the clock of [zone]. */
fun readable(
    report: String,
    zone: ZoneId,
): List<String> {
    val event = Json.parseToJsonElement(report).jsonObject
    val facts = event.getValue("properties").jsonObject
    val app = "NestBaby ${facts.text("\$app_version")}"
    return if (event.text("event") == SUMMARY) {
        summaryLines(facts) + app
    } else {
        val at = LocalDateTime.ofInstant(Instant.parse(event.text("timestamp")), zone)
        crashLines(facts) +
            listOf(
                "${dateText(at.toLocalDate())} at ${timeText(at)}",
                "$app, Android ${facts.text("\$os_version")}",
                "${facts.text("\$device_manufacturer")} ${facts.text("\$device_model")}",
            )
    }
}

private fun summaryLines(facts: JsonObject): List<String> {
    val used = Part.entries.filter { facts.text("used_${it.key}") == "true" }.joinToString { it.label }
    val unsaved =
        FORM_PARTS
            .map { it.label to facts.text("unsaved_${it.key}") }
            .filter { (_, count) -> count != WeekCount.NONE }
            .joinToString { (label, count) -> "$label ($count)" }
    return listOf(
        "Week of ${dateText(LocalDate.parse(facts.text("week")))}",
        "Days opened: ${facts.text("days_opened")}",
        "Entries saved: ${facts.text("entries_saved")}",
        "Used: ${used.ifEmpty { WeekCount.NONE }}",
        "Forms left unsaved: ${unsaved.ifEmpty { WeekCount.NONE }}",
        "Sync problems: ${facts.text("sync_problems")}",
    )
}

private fun crashLines(facts: JsonObject): List<String> {
    val error =
        facts
            .getValue("\$exception_list")
            .jsonArray
            .first()
            .jsonObject
    val handled = error.getValue("mechanism").jsonObject.text("handled") == "true"
    val frames =
        error
            .getValue("stacktrace")
            .jsonObject
            .getValue("frames")
            .jsonArray
            .map(JsonElement::jsonObject)
    val nearest = frames.lastOrNull { it.text("in_app") == "true" } ?: frames.lastOrNull()
    val line =
        nearest
            ?.get("lineno")
            ?.jsonPrimitive
            ?.int
            ?.let { ", line $it" }
            .orEmpty()
    return listOfNotNull(
        error.text("type"),
        nearest?.let { (it["filename"] as? JsonPrimitive)?.content ?: it.text("module") }?.plus(line),
        if (handled) "The app carried on" else "The app closed",
    )
}

private fun JsonObject.text(name: String): String = getValue(name).jsonPrimitive.content
