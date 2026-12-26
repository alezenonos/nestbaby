package com.alezenonos.nestbaby.importing

import com.alezenonos.nestbaby.logbook.Colour
import com.alezenonos.nestbaby.logbook.DoseUnit
import com.alezenonos.nestbaby.logbook.EVENT
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.EntryRow
import com.alezenonos.nestbaby.logbook.GrowthMeasure
import com.alezenonos.nestbaby.logbook.HealthRow
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.MAX_TENTHS
import com.alezenonos.nestbaby.logbook.MEMORY_NOTE_LIMIT
import com.alezenonos.nestbaby.logbook.MEMORY_TITLE_LIMIT
import com.alezenonos.nestbaby.logbook.MIN_TENTHS
import com.alezenonos.nestbaby.logbook.MemoryRow
import com.alezenonos.nestbaby.logbook.Texture
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.looking
import com.alezenonos.nestbaby.logbook.toRow
import com.alezenonos.nestbaby.logbook.withImported
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.math.roundToInt
import com.alezenonos.nestbaby.logbook.Milk as LoggedMilk
import com.alezenonos.nestbaby.logbook.NappyKind as LoggedNappyKind
import com.alezenonos.nestbaby.logbook.Side as LoggedSide

/** What a file becomes in the log: rows ready to save, and how many rows were [leftOut], by reason. */
data class ImportedRows(
    val entries: List<EntryRow>,
    val memories: List<MemoryRow>,
    val leftOut: Map<String, Int>,
    /** Allergies and conditions, which only a saved copy has. */
    val health: List<HealthRow> = emptyList(),
)

/**
 * This file as rows of [context]'s family and baby, written by its parent as part of the import
 * [importId]. Ids in the file never choose the family. [unsaidMilk] is the milk of the bottles that do
 * not say; without it they are left out.
 *
 * A row's id comes from the family and the file's own row id, so the same file gives the same ids each
 * time, on either parent's phone.
 */
fun ImportResult.toRows(
    context: LogContext,
    importId: String,
    unsaidMilk: LoggedMilk?,
): ImportedRows {
    val leftOut = mutableListOf<String>()
    val target = Target(context, importId, unsaidMilk) { leftOut += it }
    val entryRows = entries.filter { target.recognisable(it.sourceId) }.flatMap(target::rows)
    val memoryRows = memories.filter { target.recognisable(it.sourceId) }.mapNotNull(target::row)
    setAside.mapTo(leftOut) { "${it.type.lowercase()}, not brought in yet" }
    skipped.mapTo(leftOut) { it.reason }
    // A row listed twice is one record: the second would have the first one's id.
    return ImportedRows(
        entryRows.distinctBy { it.id },
        memoryRows.distinctBy { it.id },
        leftOut.groupingBy { it }.eachCount(),
    )
}

internal const val NO_IDENTIFIER = "no identifier in the file"
internal const val TOO_LONG = "memory too long"
private const val SECONDS_PER_MINUTE = 60L
private const val TENTHS_PER_DEGREE = 10

/** Where the rows go, and what is said of those that cannot. */
private class Target(
    private val context: LogContext,
    private val importId: String,
    private val unsaidMilk: LoggedMilk?,
    private val leaveOut: (reason: String) -> Unit,
) {
    fun recognisable(sourceId: String): Boolean {
        if (sourceId.isBlank()) leaveOut(NO_IDENTIFIER)
        return sourceId.isNotBlank()
    }

    fun rows(event: ImportedEntry): List<EntryRow> {
        // Read in UTC, where every moment has one clock time, then given the file's own time zone.
        val at = LocalDateTime.ofInstant(event.occurredAt, ZoneOffset.UTC)
        val extras = event.extras(context.familyId)
        return event.details.entries(at, event.note).mapIndexedNotNull { part, entry ->
            entry?.toRow(context, ZoneOffset.UTC)?.let {
                it.copy(
                    id = recordId(context.familyId, event.sourceId, part),
                    timeZone = event.timeZone.id,
                    details = withImported(it.details, extras),
                    importId = importId,
                )
            }
        }
    }

    fun row(memory: ImportedMemory): MemoryRow? {
        val note = memory.note.orEmpty()
        if (memory.title.length > MEMORY_TITLE_LIMIT || note.length > MEMORY_NOTE_LIMIT) {
            leaveOut(TOO_LONG)
            return null
        }
        return MemoryRow(
            id = recordId(context.familyId, memory.sourceId),
            familyId = context.familyId,
            childId = context.childId,
            title = memory.title,
            occurredOn = memory.occurredOn.toString(),
            note = note,
            authorId = context.authorId,
            importId = importId,
            photoNames = memory.photo?.let { JsonArray(listOf(JsonPrimitive(it))).toString() },
        )
    }

    /** One entry per part of the event, null for a part that is left out, so the others keep their place. */
    private fun EntryDetails.entries(
        at: LocalDateTime,
        note: String?,
    ): List<Entry?> =
        when (this) {
            is Bottle -> portions.map { bottle(at, it, note.orEmpty()) }
            is Breastfeed -> sides(at)
            is Solids -> listOf(Entry.Solids(at, YOU, foods.joinToString(", ")))
            is Nappy -> {
                val text = listOfNotNull("Blowout".takeIf { blowout }, note).joinToString(". ")
                val nappy = Entry.Nappy(at, YOU, LoggedNappyKind.valueOf(kind.name), rash = false, note = text)
                listOf(nappy.looking(TEXTURES.firstIn(texture), COLOURS.firstIn(colour)))
            }
            is Medicine -> doses.map { medicine(at, it) }
            is Temperature -> listOf(temperature(at))
            is Growth -> listOf(growth(at))
            is Vaccine -> names.map { Entry.Vaccine(at, YOU, it) }
        }

    private fun Bottle.bottle(
        at: LocalDateTime,
        portion: MilkPortion,
        note: String,
    ): Entry? {
        val milk =
            when (portion.milk) {
                Milk.BREAST_MILK -> LoggedMilk.EXPRESSED
                Milk.FORMULA -> LoggedMilk.FORMULA
                Milk.UNSPECIFIED -> if (formulaName != null) LoggedMilk.FORMULA else unsaidMilk
            }
        if (milk == null) {
            leaveOut("bottle that does not say which milk")
            return null
        }
        val brand = formulaName.orEmpty().takeIf { milk == LoggedMilk.FORMULA }.orEmpty()
        return Entry.Bottle(at, YOU, portion.ml?.roundToInt() ?: 0, milk, note, brand = brand)
    }

    /** The sides in the order they were given, the second starting as the first ends. */
    private fun Breastfeed.sides(at: LocalDateTime): List<Entry?> {
        val seconds = mapOf(Side.LEFT to leftSeconds, Side.RIGHT to rightSeconds).filterValues { it > 0 }
        val first = firstSide ?: lastSide?.other?.takeIf { it in seconds } ?: lastSide ?: Side.LEFT
        var start = at
        val timed =
            listOf(first, first.other).mapNotNull { side ->
                seconds[side]?.let { length ->
                    val end = start.plusSeconds(length)
                    val minutes = ((length + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE).toInt()
                    Entry.Breastfeed(start, YOU, side.logged, minutes, ended = end).also { start = end }
                }
            }
        val unknown = timed.isEmpty() && firstSide == null && lastSide == null
        if (unknown) leaveOut("breastfeed without a side or a length")
        // No minutes at all would mean it is still going on, so none are recorded as 0.
        return if (timed.isEmpty() && !unknown) {
            listOf(Entry.Breastfeed(at, YOU, first.logged, minutes = 0))
        } else {
            timed
        }
    }

    private fun medicine(
        at: LocalDateTime,
        dose: Dose,
    ): Entry? {
        if (dose.amount == null) return Entry.Medicine(at, YOU, dose.name, amount = "", DoseUnit.ML)
        // The file counts one drop, two drops and so on all as DROP.
        val unit = if (dose.unit == "DROP") DoseUnit.DROPS else DoseUnit.entries.firstOrNull { it.name == dose.unit }
        val refusal =
            when {
                unit == null -> "medicine measured in ${dose.unit}"
                dose.amount <= 0 -> "medicine with a dose of 0"
                else -> null
            }
        refusal?.let(leaveOut)
        val amount = BigDecimal.valueOf(dose.amount).stripTrailingZeros().toPlainString()
        return unit?.takeIf { refusal == null }?.let { Entry.Medicine(at, YOU, dose.name, amount, it) }
    }

    private fun Temperature.temperature(at: LocalDateTime): Entry? {
        val tenths = (celsius * TENTHS_PER_DEGREE).roundToInt()
        if (tenths in MIN_TENTHS..MAX_TENTHS) return Entry.Temperature(at, YOU, tenths)
        leaveOut("temperature outside 34 to 43 °C")
        return null
    }

    /** What the form would accept of the measurements; null when that is none of them. */
    private fun Growth.growth(at: LocalDateTime): Entry? {
        val grams = GrowthMeasure.WEIGHT.accepted(kilograms)
        val length = GrowthMeasure.LENGTH.accepted(lengthCm)
        val head = GrowthMeasure.HEAD.accepted(headCm)
        return if (grams == null && length == null && head == null) null else Entry.Growth(at, YOU, grams, length, head)
    }

    private fun GrowthMeasure.accepted(value: Double?): Int? {
        val whole = value?.let { smallest(BigDecimal.valueOf(it)).toDouble().roundToInt() }
        if (whole == null || whole in range) return whole
        leaveOut("${label.lowercase()} outside ${text(range.first)} to ${text(range.last)}")
        return null
    }
}

private val Side.other get() = if (this == Side.LEFT) Side.RIGHT else Side.LEFT

private val Side.logged get() = LoggedSide.valueOf(name)

/** The app's words for the textures and colours in the file, in lower case. */
private val TEXTURES =
    mapOf(
        "run" to Texture.RUNNY,
        "mush" to Texture.MUSHY,
        "solid" to Texture.FIRM,
        "pebble" to Texture.PEBBLY,
        "mucous" to Texture.SLIMY,
    )
private val COLOURS = Colour.entries.associateBy { it.label } + listOf("grey", "gray").associateWith { Colour.GREY }

/** The first of the words in [text] that is known here, as a cell can hold several. */
private fun <T> Map<String, T>.firstIn(text: String?): T? =
    text
        .orEmpty()
        .lowercase()
        .split(',', '\n')
        .firstNotNullOfOrNull { this[it.trim()] }

/**
 * What the file says that the app has no place to show yet, so it is not lost, and for a bottle which one of the file
 * it was, as it may become two entries.
 */
private fun ImportedEntry.extras(familyId: String): JsonObject {
    val showsNote = details is Bottle || details is Nappy
    val fields =
        listOf(
            "note" to note.takeUnless { showsNote },
            "photo" to photo,
            EVENT to recordId(familyId, sourceId).takeIf { details is Bottle },
            "meal" to (details as? Solids)?.meal?.name?.lowercase(),
            "colour" to (details as? Nappy)?.colour,
            "texture" to (details as? Nappy)?.texture,
        )
    return JsonObject(fields.mapNotNull { (name, value) -> value?.let { name to JsonPrimitive(it) } }.toMap())
}
