package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import java.math.RoundingMode

/** Whose growth curves to draw; the published curves differ for girls and boys. [key] is how it is saved. */
enum class Sex(
    val key: String,
    val label: String,
) {
    GIRL("girl", "Girl"),
    BOY("boy", "Boy"),
    ;

    companion object {
        /** The answer saved as [key]; null for none, or one this version does not know. */
        fun of(key: String?): Sex? = entries.firstOrNull { it.key == key }
    }
}

/** One published curve: [percentile] of every 100 healthy babies are below it at each age. */
data class GrowthCurve(
    val percentile: Int,
    val points: List<GrowthPoint>,
) {
    /** The curve up to the first point at or past [days], where the chart ends. */
    fun until(days: Double): GrowthCurve {
        val end = points.indexOfFirst { it.ageDays >= days }
        return if (end < 0) this else copy(points = points.take(end + 1))
    }
}

/** The curves up to [days], where the chart ends, without those that only begin after it. */
fun List<GrowthCurve>.within(days: Double): List<GrowthCurve> = map { it.until(days) }.filter { it.points.size > 1 }

/**
 * The published curves, read from [csv]: a header, then a row per sex, measure and day. Its own comments,
 * which start with #, say where the numbers are from.
 */
class GrowthTable(
    csv: String,
) {
    private val rows = csv.lines().filterNot { it.isBlank() || it.startsWith("#") }.map { it.split(',') }

    /** The curves of [measure] for [sex], lowest first, from birth to five years. */
    fun curves(
        sex: Sex,
        measure: GrowthMeasure,
    ): List<GrowthCurve> {
        val own = rows.filter { it[0] == sex.key && it[1] == measure.name.lowercase() }
        return rows.first().drop(FIRST_CURVE).mapIndexed { i, percentile ->
            val column = FIRST_CURVE + i
            GrowthCurve(percentile.toInt(), own.map { GrowthPoint(it[DAY].toInt(), measure.ofPublished(it[column])) })
        }
    }

    private companion object {
        const val DAY = 2
        const val FIRST_CURVE = 3
    }
}

/** Saves which curves the family's baby has, on the baby itself, so both parents see the same. */
class CurveChoice(
    context: Flow<LogContext?>,
    scope: CoroutineScope,
    private val save: suspend (childId: String, sex: String?) -> Unit,
) {
    private val writes = FamilyWrites(context, scope)

    /** Null takes the answer back, and the curves with it. */
    fun choose(sex: Sex?) = writes.write { save(it.childId, sex?.key) }
}

/** The published [value], in the unit parents read, as this measure's whole number. */
private fun GrowthMeasure.ofPublished(value: String): Int {
    val exact = smallest(BigDecimal(value))
    return exact.setScale(0, RoundingMode.HALF_UP).toInt()
}
