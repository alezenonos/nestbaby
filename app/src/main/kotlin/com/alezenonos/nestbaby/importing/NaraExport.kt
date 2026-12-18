package com.alezenonos.nestbaby.importing

import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Reads the CSV data export of the Nara Baby app.
 *
 * Each row becomes an entry, a memory, the baby profile, a row set aside for a later feature, or a
 * skipped row with its reason; one unreadable row never stops the rest. Photos are referred to by file
 * name only, as the export holds no image data (see [ImportResult.matchPhotos]).
 *
 * @throws IllegalArgumentException if [csv] is not this export.
 */
fun readNaraExport(csv: String): ImportResult {
    val rows = parseCsv(csv)
    val header = rows.firstOrNull().orEmpty()
    val missing = REQUIRED_COLUMNS - header.toSet()
    require(missing.isEmpty()) { "Not a Nara Baby export; missing columns $missing" }

    var child: ImportedChild? = null
    val entries = mutableListOf<ImportedEntry>()
    val memories = mutableListOf<ImportedMemory>()
    val setAside = mutableListOf<SetAsideRow>()
    val skipped = mutableListOf<SkippedRow>()

    for (values in rows.drop(1)) {
        if (values.all { it.isEmpty() }) continue
        val row = Row(header.zip(values).toMap())
        try {
            when (val type = row["Type"]) {
                "Profile" -> child = row.child()
                "Baby First" -> memories += row.memory(row.required("[Baby First] Baby First"))
                "Milestone" -> memories += row.memory(row.required("[Milestone] Milestone"))
                in SET_ASIDE_TYPES -> setAside += SetAsideRow(row.id, type!!, row.fields.filterValues { it.isNotEmpty() })
                else -> entries += row.entry(row.details(type))
            }
        } catch (e: UnreadableRow) {
            skipped += SkippedRow(row.id, e.reason)
        }
    }
    return ImportResult(child, entries, memories, setAside, skipped)
}

private val REQUIRED_COLUMNS = setOf("Type", "Start Date/time (Epoch)", "Time Zone", "Created By Caregiver", "_activityKey")

/** Kinds nestbaby will track later; their rows are kept whole. */
private val SET_ASIDE_TYPES = setOf("Growth", "Sleep")

private class UnreadableRow(
    val reason: String,
) : Exception(reason)

private class Row(
    val fields: Map<String, String>,
) {
    val id = fields["_activityKey"].orEmpty()

    operator fun get(column: String): String? = fields[column]?.takeIf { it.isNotEmpty() }

    fun required(column: String): String = this[column] ?: throw UnreadableRow("missing $column")

    fun lines(column: String): List<String> = required(column).lines().map { it.trim() }.filter { it.isNotEmpty() }

    val occurredAt: Instant
        get() =
            required("Start Date/time (Epoch)").toLongOrNull()?.let(Instant::ofEpochMilli)
                ?: throw UnreadableRow("unreadable time")

    val timeZone: ZoneId
        get() =
            try {
                ZoneId.of(required("Time Zone"))
            } catch (e: DateTimeException) {
                throw UnreadableRow("unknown time zone ${this["Time Zone"]}")
            }

    fun entry(details: EntryDetails) =
        ImportedEntry(id, occurredAt, timeZone, required("Created By Caregiver"), this["Note"], this["Photo"], details)

    fun memory(title: String) =
        ImportedMemory(
            id,
            title,
            occurredAt.atZone(timeZone).toLocalDate(),
            required("Created By Caregiver"),
            this["Note"],
            this["Photo"],
        )

    fun child() =
        ImportedChild(
            required("Profile Name"),
            this["[Profile] Birth Date"]?.let {
                runCatching { LocalDate.parse(it) }.getOrElse { throw UnreadableRow("unreadable birth date") }
            },
            this["[Profile] Sex"],
        )

    fun details(type: String?): EntryDetails =
        when (type) {
            "Bottle Feed" -> bottle()
            "Breastfeed" ->
                Breastfeed(
                    side("[Breastfeed] Begin Side"),
                    side("[Breastfeed] End Side"),
                    seconds("[Breastfeed] Left Duration (Seconds)"),
                    seconds("[Breastfeed] Right Duration (Seconds)"),
                )
            "Solid Feed" -> Solids(lines("[Solid Feed] Food"), this["[Solid Feed] Meal"]?.let { enumOf<Meal>(it, "meal") })
            "Diaper" ->
                Nappy(
                    NAPPY_KINDS[required("[Diaper] Type")] ?: throw UnreadableRow("unknown nappy kind ${this["[Diaper] Type"]}"),
                    blowout = this["[Diaper] Detail"] == "Blowout",
                    colour = this["[Diaper] Dirty Color"],
                    texture = this["[Diaper] Dirty Texture"],
                )
            "Medical" -> medical()
            "Vaccine" -> Vaccine(lines("[Vaccine] Vaccine"))
            else -> throw UnreadableRow("unknown type $type")
        }

    private fun bottle(): Bottle {
        val portions =
            listOfNotNull(
                millilitres("[Bottle Feed] Breast Milk Volume")?.let { MilkPortion(Milk.BREAST_MILK, it) },
                millilitres("[Bottle Feed] Formula Volume")?.let { MilkPortion(Milk.FORMULA, it) },
                millilitres("[Bottle Feed] Volume")?.let { MilkPortion(Milk.UNSPECIFIED, it) },
            )
        return Bottle(portions.ifEmpty { listOf(MilkPortion(milkType(), null)) }, this["[Bottle Feed] Formula Name"])
    }

    private fun milkType(): Milk =
        when (this["[Bottle Feed] Type"]) {
            "Breast Milk" -> Milk.BREAST_MILK
            "Formula" -> Milk.FORMULA
            else -> Milk.UNSPECIFIED
        }

    private fun medical(): EntryDetails {
        if (this["[Medical] Medication"] != null && this["[Medical] Temperature"] != null) {
            throw UnreadableRow("both medicine and temperature")
        }
        this["[Medical] Medication"]?.let { return Medicine(lines("[Medical] Medication").map(::dose)) }
        this["[Medical] Temperature"]?.let {
            val unit = this["[Medical] Temperature Unit"]
            if (unit != "C") throw UnreadableRow("unsupported unit $unit")
            return Temperature(number(it))
        }
        throw UnreadableRow("no medicine or temperature")
    }

    private fun dose(line: String): Dose {
        val match = DOSE.matchEntire(line) ?: return Dose(line, null, null)
        return Dose(match.groupValues[1], number(match.groupValues[2]), match.groupValues[3])
    }

    private fun millilitres(column: String): Double? {
        val amount = this[column] ?: return null
        val unit = this["$column Unit"]
        if (unit != "ML") throw UnreadableRow("unsupported unit $unit")
        return number(amount)
    }

    private fun side(column: String): Side? = this[column]?.substringBefore('.')?.let { enumOf<Side>(it, "side") }

    private fun seconds(column: String): Long = this[column]?.let { it.toLongOrNull() ?: throw UnreadableRow("unreadable $column") } ?: 0

    private fun number(value: String): Double = value.toDoubleOrNull() ?: throw UnreadableRow("unreadable number $value")

    private inline fun <reified T : Enum<T>> enumOf(
        value: String,
        what: String,
    ): T = enumValues<T>().firstOrNull { it.name == value } ?: throw UnreadableRow("unknown $what $value")
}

private val NAPPY_KINDS = mapOf("Wet" to NappyKind.WET, "Dirty" to NappyKind.DIRTY, "Dirty Wet" to NappyKind.BOTH, "Dry" to NappyKind.DRY)

/** "Name, 2.5 (ML)": a medicine with its dose. */
private val DOSE = Regex("""(.+), ([\d.]+) \((\w+)\)""")
