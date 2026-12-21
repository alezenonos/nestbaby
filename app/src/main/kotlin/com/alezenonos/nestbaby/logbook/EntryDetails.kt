package com.alezenonos.nestbaby.logbook

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.LocalDateTime

// How each kind of entry is written into a row's `details` JSON and read back, as in the design's table.
// Enum values are stored as lower-case words so reordering an enum never changes saved data.

internal fun Entry.typeName(): String =
    when (this) {
        is Entry.Bottle -> "bottle"
        is Entry.Breastfeed -> "breastfeed"
        is Entry.Solids -> "solids"
        is Entry.Nappy -> "nappy"
        is Entry.Medicine -> "medicine"
        is Entry.Temperature -> "temperature"
        is Entry.Vaccine -> "vaccine"
        is Entry.Growth -> "growth"
    }

internal fun Entry.details(): JsonObject =
    buildJsonObject {
        when (val entry = this@details) {
            is Entry.Bottle -> {
                put("ml", entry.millilitres)
                put("milk", entry.milk.word())
                if (entry.note.isNotBlank()) put("note", entry.note)
                if (entry.brand.isNotBlank()) put("brand", entry.brand)
                if (entry.variation.isNotBlank()) put("variation", entry.variation)
            }
            is Entry.Breastfeed -> {
                put("side", entry.side.word())
                entry.minutes?.let { put("minutes", it) }
            }
            is Entry.Solids -> {
                put("food", entry.food)
                put("grams", entry.grams)
            }
            is Entry.Nappy -> {
                put("kind", entry.kind.word())
                put("rash", entry.rash)
                if (entry.note.isNotBlank()) put("note", entry.note)
            }
            is Entry.Medicine -> {
                put("name", entry.name)
                put("amount", entry.amount)
                put("unit", entry.unit.word())
            }
            is Entry.Temperature -> put("tenths", entry.tenths)
            is Entry.Vaccine -> put("name", entry.name)
            is Entry.Growth -> putMeasured(entry)
        }
    }

/** What every kind of entry carries besides its details. */
internal data class Stamp(
    val id: String,
    val at: LocalDateTime,
    val by: String,
    val changedBy: String?,
    val ended: LocalDateTime? = null,
)

/** Builds the entry; throws when a field is missing or wrong, which the caller turns into null. */
internal fun JsonObject.toEntryOrNull(
    type: String,
    s: Stamp,
): Entry? =
    when (type) {
        "bottle" -> {
            val milk = enumOf<Milk>(text("milk"))
            val (brand, variation) = optional("brand") to optional("variation")
            Entry.Bottle(s.at, s.by, int("ml"), milk, note(), s.id, s.changedBy, brand, variation)
        }
        "breastfeed" -> {
            val minutes = this["minutes"]?.let { int("minutes") }
            Entry.Breastfeed(s.at, s.by, enumOf<Side>(text("side")), minutes, s.id, s.changedBy, s.ended)
        }
        "solids" -> Entry.Solids(s.at, s.by, text("food"), int("grams"), s.id, s.changedBy)
        "nappy" -> Entry.Nappy(s.at, s.by, enumOf<NappyKind>(text("kind")), bool("rash"), note(), s.id, s.changedBy)
        "medicine" -> {
            val unit = enumOf<DoseUnit>(text("unit"))
            Entry.Medicine(s.at, s.by, text("name"), text("amount"), unit, s.id, s.changedBy)
        }
        "temperature" -> Entry.Temperature(s.at, s.by, int("tenths"), s.id, s.changedBy)
        "vaccine" -> Entry.Vaccine(s.at, s.by, text("name"), s.id, s.changedBy)
        "growth" -> toGrowth(s)
        else -> null
    }

private fun JsonObject.field(name: String): JsonPrimitive = requireNotNull(this[name]).jsonPrimitive

private fun JsonObject.text(name: String): String = field(name).also { require(it.isString) }.content

private fun JsonObject.int(name: String): Int = requireNotNull(field(name).intOrNull)

private fun JsonObject.bool(name: String): Boolean = requireNotNull(field(name).booleanOrNull)

private fun JsonObject.note(): String = optional("note")

private fun JsonObject.optional(name: String): String = this[name]?.let { text(name) }.orEmpty()

private fun Enum<*>.word(): String = name.lowercase()

private inline fun <reified T : Enum<T>> enumOf(word: String): T = enumValues<T>().first { it.word() == word }
