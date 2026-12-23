package com.alezenonos.nestbaby.logbook

import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private const val GRAM_PLACES = 3
private const val MIN_GRAMS = 300
private const val MAX_GRAMS_WEIGHED = 40_000
private const val MIN_LENGTH_MM = 200
private const val MAX_LENGTH_MM = 1_300
private const val MIN_HEAD_MM = 150
private const val MAX_HEAD_MM = 600
private const val GRAMS_STEP = 100
private const val MM_STEP = 10

/**
 * One of the things a growth entry measures. Values are whole numbers of its smallest unit (grams or
 * millimetres), which is [decimals] places below the [unit] a parent types and reads.
 *
 * [range] only catches slips of the keyboard, such as grams typed as kilograms; it says nothing about
 * what is usual for a baby. [axisStep] is the finest step of the chart's axis.
 */
enum class GrowthMeasure(
    val label: String,
    val unit: String,
    private val decimals: Int,
    val range: IntRange,
    val axisStep: Int,
) {
    WEIGHT("Weight", "kg", GRAM_PLACES, MIN_GRAMS..MAX_GRAMS_WEIGHED, GRAMS_STEP),
    LENGTH("Length", "cm", 1, MIN_LENGTH_MM..MAX_LENGTH_MM, MM_STEP),
    HEAD("Head size", "cm", 1, MIN_HEAD_MM..MAX_HEAD_MM, MM_STEP),
    ;

    /** What [entry] measured, or null when it did not. */
    fun of(entry: Entry.Growth): Int? =
        when (this) {
            WEIGHT -> entry.grams
            LENGTH -> entry.lengthMm
            HEAD -> entry.headMm
        }

    /** The value [typed] in [unit], with a point or a comma; null if it is no number, too fine or outside [range]. */
    fun parse(typed: String): Int? =
        parseAmount(typed)
            ?.let { runCatching { smallest(BigDecimal(it)).intValueExact() }.getOrNull() }
            ?.takeIf { it in range }

    /** What is wrong with [typed], in words for under the field; null when nothing is, or nothing was typed. */
    fun problem(typed: String): String? {
        if (typed.isBlank() || parse(typed) != null) return null
        val value = parseAmount(typed)?.let { smallest(BigDecimal(it)) }
        val tooFine = value != null && value >= BigDecimal(range.first) && value <= BigDecimal(range.last)
        return if (tooFine) {
            "Use at most $decimals decimal${if (decimals == 1) "" else "s"}"
        } else {
            "Enter $unit from ${number(range.first)} to ${number(range.last)}"
        }
    }

    /** [amount] in [unit] as grams or millimetres. */
    internal fun smallest(amount: BigDecimal): BigDecimal = amount.movePointRight(decimals)

    /** [value] as a plain number in [unit] with at least one decimal, "5.24". */
    fun number(value: Int): String {
        val exact = BigDecimal.valueOf(value.toLong(), decimals).stripTrailingZeros()
        return exact.setScale(maxOf(exact.scale(), 1)).toPlainString()
    }

    /** [value] with its unit, "5.24 kg". */
    fun text(value: Int): String = "${number(value)} $unit"
}

/** One line of the measures [value] gives, "5.2 kg · 58.0 cm · head 38.5 cm"; null when it gives none. */
internal fun growthText(value: (GrowthMeasure) -> Int?): String? =
    GrowthMeasure.entries
        .mapNotNull { measure ->
            value(measure)?.let { if (measure == GrowthMeasure.HEAD) "head ${measure.text(it)}" else measure.text(it) }
        }.joinToString(" · ")
        .ifEmpty { null }

/** The growth entries, newest first. */
fun Logbook.growth(): List<Entry.Growth> = entries.filterIsInstance<Entry.Growth>()

/** The newest value of each measure on one line, or null when nothing was ever measured. */
fun Logbook.latestGrowth(): String? = growthText { measure -> growth().firstNotNullOfOrNull(measure::of) }

/** One measurement on a chart: the baby's age in days and the value. */
data class GrowthPoint(
    val ageDays: Int,
    val value: Int,
)

/** Every value of [measure], oldest first, by the baby's age; anything dated before [born] is left off. */
fun Logbook.growthPoints(
    measure: GrowthMeasure,
    born: LocalDate,
): List<GrowthPoint> =
    growth()
        .mapNotNull { entry ->
            val age = ChronoUnit.DAYS.between(born, entry.at.toLocalDate()).toInt()
            measure.of(entry)?.takeIf { age >= 0 }?.let { GrowthPoint(age, it) }
        }.reversed()

/** The days in an average month, as growth charts count age. */
const val DAYS_PER_MONTH = 30.4375

private const val MAX_STEPS = 5
private const val TEN = 10
private val ROUND_STEPS = listOf(1, 2, 5)
private val MONTH_STEPS = listOf(1, 2, 3, 6, 12, 24)

/**
 * Where the lines of a chart's value axis go: round steps no finer than [finest] (a power of ten), at most
 * five of them, that hold everything from [low] to [high].
 */
fun axisSteps(
    low: Int,
    high: Int,
    finest: Int,
): List<Int> {
    val step =
        generateSequence(finest) { it * TEN }
            .flatMap { power -> ROUND_STEPS.map { it * power } }
            .first { (roundUp(high, it) - low / it * it) / it <= MAX_STEPS }
    val from = low / step * step
    val to = roundUp(high, step)
    // One value right on a line gets a step of room on each side.
    return if (from == to) listOf(from - step, from, from + step) else (from..to step step).toList()
}

/** Where the age axis is marked, in months from birth: enough to hold [ageDays], at most five steps. */
fun ageAxisMonths(ageDays: Int): List<Int> {
    val months = (ageDays / DAYS_PER_MONTH).toInt() + 1
    val step = MONTH_STEPS.firstOrNull { roundUp(months, it) / it <= MAX_STEPS } ?: MONTH_STEPS.last()
    return (0..roundUp(months, step) step step).toList()
}

private fun roundUp(
    value: Int,
    step: Int,
): Int = (value + step - 1) / step * step
