package com.alezenonos.nestbaby.logbook

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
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
        is Entry.Cream -> "cream"
    }

internal fun Entry.details(): JsonObject =
    buildJsonObject {
        when (val entry = this@details) {
            is Entry.Bottle -> putBottle(entry)
            is Entry.Breastfeed -> {
                put("side", entry.side.word())
                entry.minutes?.let { put("minutes", it) }
            }
            is Entry.Solids -> {
                put("food", entry.food)
                putWord("size", entry.size)
                entry.grams?.let { put("grams", it) }
                putMarks(entry.marks)
            }
            is Entry.Nappy -> {
                put("kind", entry.kind.word())
                put("rash", entry.rash)
                if (entry.note.isNotBlank()) put("note", entry.note)
                putWord("texture", entry.texture)
                putWord("colour", entry.colour)
            }
            is Entry.Medicine -> {
                put("name", entry.name)
                put("amount", entry.amount)
                put("unit", entry.unit.word())
            }
            is Entry.Temperature -> put("tenths", entry.tenths)
            is Entry.Vaccine -> put("name", entry.name)
            is Entry.Growth -> putMeasured(entry)
            is Entry.Cream -> put("name", entry.name)
        }
    }

private fun JsonObjectBuilder.putBottle(entry: Entry.Bottle) {
    put("ml", entry.millilitres)
    put("milk", entry.milk.word())
    if (entry.note.isNotBlank()) put("note", entry.note)
    if (entry.brand.isNotBlank()) put("brand", entry.brand)
    if (entry.variation.isNotBlank()) put("variation", entry.variation)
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
        "solids" -> {
            val grams = this["grams"]?.let { int("grams") }
            val size = enumOrNull<Portion>("size")
            Entry.Solids(s.at, s.by, text("food"), grams, s.id, s.changedBy, size, toMarks())
        }
        "nappy" -> {
            val kind = enumOf<NappyKind>(text("kind"))
            val texture = enumOrNull<Texture>("texture")
            val colour = enumOrNull<Colour>("colour")
            Entry.Nappy(s.at, s.by, kind, bool("rash"), note(), s.id, s.changedBy, texture, colour)
        }
        "medicine" -> {
            val unit = enumOf<DoseUnit>(text("unit"))
            Entry.Medicine(s.at, s.by, text("name"), text("amount"), unit, s.id, s.changedBy)
        }
        "temperature" -> Entry.Temperature(s.at, s.by, int("tenths"), s.id, s.changedBy)
        "vaccine" -> Entry.Vaccine(s.at, s.by, text("name"), s.id, s.changedBy)
        "growth" -> toGrowth(s)
        "cream" -> Entry.Cream(s.at, s.by, text("name"), s.id, s.changedBy)
        else -> null
    }

private fun JsonObject.note(): String = optional("note")
