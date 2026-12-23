package com.alezenonos.nestbaby.logbook

import java.math.BigDecimal
import java.util.Locale

private val amountPattern = Regex("""\d+([.,]\d+)?""")

/**
 * A typed medicine amount as it will be stored and shown, or null when it is not a number above 0.
 *
 * Digits with at most one decimal point or comma; the comma becomes a point and surrounding spaces
 * go. Nothing else changes, so "2.50" stays "2.50": the dose shown is the dose typed.
 */
fun parseAmount(typed: String): String? {
    val amount = typed.trim().replace(',', '.')
    if (!amountPattern.matches(amount)) return null
    return amount.takeIf { BigDecimal(it).signum() > 0 }
}

/**
 * The amount to save for an edited dose, or null when [typed] cannot be saved. It may stay blank only when it
 * was blank [before], as in a record brought in without a dose: no parent has to make one up.
 */
fun editedAmount(
    typed: String,
    before: String?,
): String? = parseAmount(typed) ?: "".takeIf { typed.isBlank() && before == "" }

/** A dose in words, "2.5 ml" or "2 tablets", with the [amount] exactly as it was typed. */
fun doseText(
    amount: String,
    unit: DoseUnit,
): String = "$amount ${if (amount.toBigDecimalOrNull()?.compareTo(BigDecimal.ONE) == 0) unit.one else unit.many}"

private val LEAST_DOSE = BigDecimal("0.01")

/**
 * What to ask before saving a dose so large or small that it may be a slip of the keyboard, such as 25 for
 * 2.5; null for any other, and for the dose already [logged]. The limits only catch typing: they say nothing
 * about what is safe for a baby.
 */
fun doseQuestion(
    amount: String,
    unit: DoseUnit,
    logged: Entry.Medicine? = null,
): String? {
    val size = amount.toBigDecimalOrNull()
    val odd =
        when {
            size == null || (amount == logged?.amount && unit == logged.unit) -> null
            size > BigDecimal(unit.most) -> "a lot"
            size < LEAST_DOSE -> "very little"
            else -> null
        }
    return odd?.let { "${doseText(amount, unit)} is $it. Is that right?" }
}

/** Where the temperature stepper starts: 37.0 °C, in tenths of a degree. */
const val START_TENTHS = 370

/** The lowest temperature the form accepts, 34.0 °C; anything lower is taken as a typing mistake. */
const val MIN_TENTHS = 340

/** The highest temperature the form accepts, 43.0 °C. */
const val MAX_TENTHS = 430

private const val TENTHS_PER_DEGREE = 10

/** The temperature after one tap on + ([up]) or −: a tenth of a degree, kept between the limits. */
fun stepTemperature(
    tenths: Int,
    up: Boolean,
): Int = (tenths + if (up) 1 else -1).coerceIn(MIN_TENTHS, MAX_TENTHS)

/** A temperature with one decimal, "37.8". */
fun temperatureText(tenths: Int): String {
    val degrees = tenths / TENTHS_PER_DEGREE
    return String.format(Locale.ROOT, "%d.%d", degrees, tenths % TENTHS_PER_DEGREE)
}

/** The medicine names already logged, newest first, each once: offered first on the medicine form. */
fun Logbook.medicineNames(): List<String> = entries.filterIsInstance<Entry.Medicine>().map { it.name }.distinct()

/** The vaccine names already logged, newest first, each once. */
fun Logbook.vaccineNames(): List<String> = entries.filterIsInstance<Entry.Vaccine>().map { it.name }.distinct()
