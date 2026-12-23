package com.alezenonos.nestbaby.importing

/** Reads the fields of a Nara Baby export row of the given [type] into nestbaby's entry details. */
internal fun Row.details(type: String): EntryDetails =
    when (type) {
        "Bottle Feed" -> bottle()
        "Breastfeed" -> breastfeed()
        "Solid Feed" -> solids()
        "Diaper" -> nappy()
        "Medical" -> medical()
        "Vaccine" -> Vaccine(lines("[Vaccine] Vaccine"))
        "Growth" -> growth()
        else -> throw UnreadableRow("unknown type $type")
    }

/** Solids are kept even when no food was named: they were eaten. */
private fun Row.solids() =
    Solids(
        this["[Solid Feed] Food"].orEmpty().nonBlankLines(),
        this["[Solid Feed] Meal"]?.let { enumOf<Meal>(it, "meal") },
    )

/** Milk types that put breast milk or formula in the bottle, even when no amount was recorded. */
private val BREAST_MILK_TYPES = setOf("Breast Milk", "Breast Milk Formula")
private val FORMULA_TYPES = setOf("Formula", "Breast Milk Formula")

private fun Row.bottle(): Bottle {
    val type = this["[Bottle Feed] Type"]
    val breastMilk = millilitres("[Bottle Feed] Breast Milk Volume")
    val formula = millilitres("[Bottle Feed] Formula Volume")
    val unspecified = millilitres("[Bottle Feed] Volume")
    val portions =
        buildList {
            if (breastMilk != null || type in BREAST_MILK_TYPES) add(MilkPortion(Milk.BREAST_MILK, breastMilk))
            if (formula != null || type in FORMULA_TYPES) add(MilkPortion(Milk.FORMULA, formula))
            if (unspecified != null || isEmpty()) add(MilkPortion(Milk.UNSPECIFIED, unspecified))
        }
    return Bottle(portions, this["[Bottle Feed] Formula Name"])
}

private fun Row.millilitres(column: String): Double? = measured(column, "ML")

/** The number in [column], null when empty; the export writes its unit in the next column. */
private fun Row.measured(
    column: String,
    expected: String,
): Double? {
    val amount = this[column] ?: return null
    val unit = this["$column Unit"]
    if (unit != expected) throw UnreadableRow("unsupported unit $unit")
    return number(amount)
}

private fun Row.breastfeed(): Breastfeed {
    // A side typed in by hand carries a ".nonTimer" suffix.
    fun side(column: String) = this[column]?.substringBefore('.')?.let { enumOf<Side>(it, "side") }

    fun seconds(column: String): Long {
        val value = this[column] ?: return 0L
        return value.toLongOrNull() ?: throw UnreadableRow("unreadable $column")
    }

    return Breastfeed(
        side("[Breastfeed] Begin Side"),
        side("[Breastfeed] End Side"),
        seconds("[Breastfeed] Left Duration (Seconds)"),
        seconds("[Breastfeed] Right Duration (Seconds)"),
    )
}

private val NAPPY_KINDS =
    mapOf("Wet" to NappyKind.WET, "Dirty" to NappyKind.DIRTY, "Dirty Wet" to NappyKind.BOTH, "Dry" to NappyKind.DRY)

private fun Row.nappy(): Nappy {
    val kind = required("[Diaper] Type")
    return Nappy(
        NAPPY_KINDS[kind] ?: throw UnreadableRow("unknown nappy kind $kind"),
        blowout = this["[Diaper] Detail"] == "Blowout",
        colour = this["[Diaper] Dirty Color"],
        texture = this["[Diaper] Dirty Texture"],
    )
}

private fun Row.medical(): EntryDetails {
    val medication = this["[Medical] Medication"]
    val temperature = this["[Medical] Temperature"]
    return when {
        medication != null && temperature != null -> throw UnreadableRow("both medicine and temperature")
        medication != null -> Medicine(lines("[Medical] Medication").map { dose(it) })
        temperature != null -> temperature(temperature)
        else -> throw UnreadableRow("no medicine or temperature")
    }
}

private fun Row.temperature(value: String): Temperature =
    when (val unit = this["[Medical] Temperature Unit"]) {
        "C" -> Temperature(number(value))
        "F" -> Temperature((number(value) - FREEZING_FAHRENHEIT) / FAHRENHEIT_PER_CELSIUS)
        else -> throw UnreadableRow("unsupported unit $unit")
    }

private const val FREEZING_FAHRENHEIT = 32
private const val FAHRENHEIT_PER_CELSIUS = 1.8

private fun Row.growth(): Growth {
    val kilograms = measured("[Growth] Weight", "KG")
    val length = measured("[Growth] Height", "CM")
    val head = measured("[Growth] Head Size", "CM")
    if (kilograms == null && length == null && head == null) throw UnreadableRow("growth without a measurement")
    return Growth(kilograms, length, head)
}

/** "Name, 2.5 (ML)": a medicine with its dose. */
private val DOSE = Regex("""(.+), ([\d.]+) \((\w+)\)""")

private fun Row.dose(line: String): Dose {
    val match = DOSE.matchEntire(line) ?: return Dose(line, null, null)
    val (name, amount, unit) = match.destructured
    return Dose(name, number(amount), unit)
}
