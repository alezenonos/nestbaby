package com.alezenonos.nestbaby.night

import com.alezenonos.nestbaby.reminders.within
import java.io.Serializable
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

internal val NIGHT_BEGINS: LocalTime = LocalTime.of(22, 0)
internal val NIGHT_ENDS: LocalTime = LocalTime.of(7, 0)

/** One way to settle the baby, with its [key] in the database and the [label] a parent picks it by. */
enum class Soothe(
    val key: String,
    val label: String,
) {
    HAND("hand", "Rest a hand"),
    CLOSE("close", "Close, no touching"),
    FAR("far", "Further away"),
    SONG("song", "Hum or sing"),
    CUDDLE("cuddle", "Pick up and cuddle"),
    MILK("milk", "Offer milk"),
}

/** Where the baby sleeps, with its [key] in the database: from bed or from a chair, the steps are the same. */
enum class Cot(
    val key: String,
    val label: String,
) {
    BESIDE("beside", "Next to our bed"),
    OWN_ROOM("own_room", "In another room"),
}

/**
 * What the parents agreed for the nights. [firstOn] gets up until [swapAt], then the other parent; without a
 * time, [firstOn] all night. [handedTo] took over at [handedAt], which counts for the rest of that night.
 * [ready] is the ready-made plan it began as, null for the parents' own, and [since] the day its first step was
 * chosen.
 */
data class NightPlan(
    val firstOn: String,
    val swapAt: LocalTime?,
    val firstStep: Soothe,
    val thenStep: Soothe,
    val handedTo: String? = null,
    val handedAt: LocalDateTime? = null,
    val ready: ReadyPlan? = null,
    val cot: Cot = Cot.BESIDE,
    val since: LocalDate? = null,
) : Serializable {
    private companion object {
        private const val serialVersionUID = 1L
    }
}

/** The parent who is [on], by their user id, and [until] when. */
data class Turn(
    val on: String,
    val until: LocalTime,
)

/** The day the night at [at] began, or null when it is not night. */
internal fun nightOf(at: LocalDateTime): LocalDate? =
    when {
        !at.toLocalTime().within(NIGHT_BEGINS, NIGHT_ENDS) -> null
        at.toLocalTime() < NIGHT_ENDS -> at.toLocalDate().minusDays(1)
        else -> at.toLocalDate()
    }

/** Whose turn it is at [at] among the family's [parents]; null when it is not night. */
fun NightPlan.turnAt(
    at: LocalDateTime,
    parents: List<String>,
): Turn? {
    val night = nightOf(at)
    if (night == null || parents.isEmpty()) return null
    val shift = shiftOf(parents)
    val swap = shift.swapAt
    return when {
        night == handedNight(parents) && handedTo != null -> Turn(handedTo, NIGHT_ENDS)
        swap == null -> Turn(shift.first, NIGHT_ENDS)
        at.toLocalTime().within(NIGHT_BEGINS, swap) -> Turn(shift.first, swap)
        else -> Turn(shift.second, NIGHT_ENDS)
    }
}

/** When [me] is off, for this phone's reminders. */
fun NightPlan.offTurns(
    me: String,
    parents: List<String>,
): OffTurns {
    val shift = shiftOf(parents)
    val swap = shift.swapAt
    val usual =
        when {
            shift.first == me -> swap?.let { OffTime(it, NIGHT_ENDS) }
            else -> OffTime(NIGHT_BEGINS, swap ?: NIGHT_ENDS)
        }
    if (handedAt == null || handedNight(parents) == null) return OffTurns(usual)
    val handed = handedAt.toLocalTime()
    val off = if (handedTo == me) usual?.endingBy(handed) else OffTime(handed, NIGHT_ENDS)
    return OffTurns(usual, handedAt, listOfNotNull(off))
}

/** Who is on and when they change over, as the Family tab says it; [nameOf] names a parent. */
fun NightPlan.summary(
    parents: List<String>,
    nameOf: (String) -> String,
): String {
    val shift = shiftOf(parents)
    return shiftText(nameOf(shift.first), nameOf(shift.second), shift.swapAt)
}

internal fun shiftText(
    first: String,
    second: String,
    swapAt: LocalTime?,
): String = if (swapAt == null) "$first all night" else "$first until $swapAt, then $second"

/** When the first turn of the night ends, among [parents]. */
internal fun NightPlan.firstTurnEnds(parents: List<String>): LocalTime = shiftOf(parents).swapAt ?: NIGHT_ENDS

private class Shift(
    val first: String,
    val second: String,
    val swapAt: LocalTime?,
)

/** The plan's turns among [parents] as they are now: one who has left the family is not on, nor swapped with. */
private fun NightPlan.shiftOf(parents: List<String>): Shift {
    val first = firstOn.takeIf { it in parents } ?: parents.firstOrNull() ?: firstOn
    val second = parents.firstOrNull { it != first }
    return Shift(first, second ?: first, swapAt.takeIf { second != null })
}

/** The night the parents last swapped in; null when they have not, or whoever took over has left. */
private fun NightPlan.handedNight(parents: List<String>): LocalDate? {
    val stillHere = handedTo in parents
    return if (stillHere) handedAt?.let(::nightOf) else null
}
