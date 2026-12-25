package com.alezenonos.nestbaby.logbook

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate
import java.time.Month
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** A decoration a parent may put on a memory. [key] is how it is saved. The first that fits a date is suggested. */
enum class Festive(
    val key: String,
    val label: String,
) {
    BIRTHDAY("birthday", "Birthday"),
    CHRISTMAS("christmas", "Christmas"),
    EASTER("easter", "Easter"),
    SUMMER("summer", "Summer"),
    ;

    companion object {
        /** The touch saved as [key]; null for none, or one this version does not know. */
        fun of(key: String?): Festive? = entries.firstOrNull { it.key == key }
    }
}

/** Which Easter a family keeps. [key] is how it is saved. */
enum class Easter(
    val key: String,
    val label: String,
) {
    ORTHODOX("orthodox", "Orthodox"),
    WESTERN("western", "Western"),
    ;

    /** Easter Sunday of [year] on today's calendar; the Orthodox one is right from 1900 to 2099. */
    fun sunday(year: Int): LocalDate = if (this == ORTHODOX) orthodoxSunday(year) else westernSunday(year)
}

/** What a family wants suggested: every touch but those turned [off], around both Easters until it picks one. */
data class FestiveChoice(
    val off: Set<Festive> = emptySet(),
    val easter: Easter? = null,
) {
    fun turn(
        touch: Festive,
        on: Boolean,
    ): FestiveChoice = copy(off = if (on) off - touch else off + touch)

    /** The touches turned off as they are saved, a JSON list of keys. */
    fun offKeys(): String = JsonArray(Festive.entries.filter { it in off }.map { JsonPrimitive(it.key) }).toString()
}

/** The choice saved as [off] and [easter]; what is missing or cannot be read leaves everything on. */
fun festiveChoice(
    off: String?,
    easter: String?,
): FestiveChoice {
    val keys = runCatching { Json.parseToJsonElement(off.orEmpty()).jsonArray.map { it.jsonPrimitive.content } }
    val touches = keys.getOrDefault(emptyList()).mapNotNull(Festive::of).toSet()
    return FestiveChoice(touches, Easter.entries.firstOrNull { it.key == easter })
}

/** What a parent can change about the touches the family wants suggested. */
interface FestiveSwitches {
    fun turn(
        touch: Festive,
        on: Boolean,
    )

    /** Keeps this [easter]; null for both. */
    fun keep(easter: Easter?)
}

/** The baby's row in the phone's database, where the family's answers are kept as text. */
interface FestiveTable {
    suspend fun off(childId: String): String?

    suspend fun saveOff(
        childId: String,
        off: String,
    )

    suspend fun saveEaster(
        childId: String,
        easter: String?,
    )
}

/**
 * Saves what the family wants suggested, on its baby in [table], so both parents see the same. A switch changes
 * the list as it is saved by then, not as it was on screen, so quick taps do not undo each other.
 */
class FestiveSettings(
    context: Flow<LogContext?>,
    scope: CoroutineScope,
    private val table: FestiveTable,
) : FestiveSwitches {
    private val writes = FamilyWrites(context, scope)

    override fun turn(
        touch: Festive,
        on: Boolean,
    ) = writes.write {
        val saved = festiveChoice(table.off(it.childId), easter = null)
        table.saveOff(it.childId, saved.turn(touch, on).offKeys())
    }

    override fun keep(easter: Easter?) = writes.write { table.saveEaster(it.childId, easter?.key) }
}

/**
 * Suggests a touch for a memory's date, from when the baby was [born], the [country] the phone is set to (its
 * two letters; summer is at the other end of the year in the south) and the family's [choice].
 */
data class FestiveTips(
    val born: LocalDate,
    val country: String = "",
    val choice: FestiveChoice = FestiveChoice(),
) {
    /** The touch to suggest on [date], or null. */
    fun on(date: LocalDate): Festive? = Festive.entries.firstOrNull { it !in choice.off && it.fits(date) }

    private fun Festive.fits(date: LocalDate): Boolean =
        when (this) {
            Festive.BIRTHDAY -> {
                val years = (date.year - 1)..(date.year + 1)
                years.filter { it > born.year }.any { year ->
                    date.within(DAYS_AROUND_BIRTHDAY, born.plusYears((year - born.year).toLong()))
                }
            }
            Festive.CHRISTMAS ->
                date.month == Month.DECEMBER || (date.month == Month.JANUARY && date.dayOfMonth <= EPIPHANY)
            Festive.EASTER ->
                (choice.easter?.let(::listOf) ?: Easter.entries).any {
                    date.within(DAYS_AROUND_EASTER, it.sunday(date.year))
                }
            Festive.SUMMER -> date.month in if (country in SOUTH) SOUTHERN_SUMMER else NORTHERN_SUMMER
        }
}

private fun LocalDate.within(
    days: Int,
    day: LocalDate,
) = abs(ChronoUnit.DAYS.between(day, this)) <= days

/** What the form offers: none, then the [chosen] and the [suggested] touch, or every touch once [all] are asked for. */
fun festiveOffers(
    chosen: Festive?,
    suggested: Festive?,
    all: Boolean,
): List<Festive?> = listOf(null) + Festive.entries.filter { all || it == chosen || it == suggested }

private const val DAYS_AROUND_BIRTHDAY = 3
private const val DAYS_AROUND_EASTER = 7
private const val EPIPHANY = 6
private val NORTHERN_SUMMER = setOf(Month.JUNE, Month.JULY, Month.AUGUST)
private val SOUTHERN_SUMMER = setOf(Month.DECEMBER, Month.JANUARY, Month.FEBRUARY)

/** Countries whose summer is from December to February. */
private val SOUTH =
    setOf("AO", "AR", "AU", "BO", "BR", "BW", "CL", "FJ", "LS", "MG", "MU", "MW", "MZ", "NA", "NZ", "PE", "PY") +
        setOf("RE", "SZ", "UY", "ZA", "ZM", "ZW")

/** Easter on the Gregorian calendar, by the method of Meeus, Jones and Butcher. */
@Suppress("MagicNumber") // The numbers are the published method's own.
private fun westernSunday(year: Int): LocalDate {
    val golden = year % 19
    val century = year / 100
    val inCentury = year % 100
    val shift = (century - (century + 8) / 25 + 1) / 3
    val epact = (19 * golden + century - century / 4 - shift + 15) % 30
    val weekday = (32 + 2 * (century % 4) + 2 * (inCentury / 4) - epact - inCentury % 4) % 7
    val late = (golden + 11 * epact + 22 * weekday) / 451
    val day = epact + weekday - 7 * late + 114
    return LocalDate.of(year, day / 31, day % 31 + 1)
}

/** Easter on the Julian calendar, by the method of Meeus, moved to today's calendar. */
@Suppress("MagicNumber") // The numbers are the published method's own.
private fun orthodoxSunday(year: Int): LocalDate {
    val moon = (19 * (year % 19) + 15) % 30
    val weekday = (2 * (year % 4) + 4 * (year % 7) - moon + 34) % 7
    val day = moon + weekday + 114
    return LocalDate.of(year, day / 31, day % 31 + 1).plusDays(13)
}
