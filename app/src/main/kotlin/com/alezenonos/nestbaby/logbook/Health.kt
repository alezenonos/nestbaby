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
