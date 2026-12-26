package com.alezenonos.nestbaby.night

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.temporal.ChronoUnit

// The ages the published guidance gives, in months. The design lists the guidance for each.
private const val SETTLES_FROM = 6
private const val NIGHT_FEED_UNTIL = 12
private const val CLOSE_UNTIL = 18
private const val BACK_UNTIL = 60

private const val NIGHTS_BEFORE_MOVING = 3L

/**
 * A plan ready to use, with its [key] in the database, its two [steps] and how many [months] old a baby it suits.
 * [guidance] says whose published advice it follows.
 */
enum class ReadyPlan(
    val key: String,
    val label: String,
    val guidance: String,
    internal val steps: Pair<Soothe, Soothe>,
    private val months: IntRange,
) {
    SHARE(
        "share",
        "Feed, settle, share the night",
        "Follows the Irish health service's advice for 0 to 6 months.",
        Soothe.MILK to Soothe.CUDDLE,
        0 until SETTLES_FROM,
    ),
    CLOSE(
        "close",
        "Stay close",
        "Follows the Raising Children Network's advice for 6 to 18 months.",
        Soothe.HAND to Soothe.CUDDLE,
        SETTLES_FROM until CLOSE_UNTIL,
    ),
    CLOSE_MILK(
        "close_milk",
        "Stay close, with a night feed",
        "Follows the Raising Children Network's advice for 6 to 18 months, with a feed added.",
        Soothe.HAND to Soothe.MILK,
        SETTLES_FROM until NIGHT_FEED_UNTIL,
    ),
    BACK(
        "back",
        "Move back bit by bit",
        "Follows the Raising Children Network's advice for 6 months to 5 years. It usually takes 1 to 3 weeks, " +
            "and the first nights can be the hardest.",
        Soothe.HAND to Soothe.CUDDLE,
        SETTLES_FROM until BACK_UNTIL,
    ),
    ;

    /** What it asks of the parents of [baby]. */
    fun says(baby: String): String =
        when (this) {
            SHARE -> "No settling method: at this age babies need to feed at night."
            CLOSE -> "Stay within reach until $baby sleeps."
            CLOSE_MILK -> "For a baby who still has milk at night."
            BACK -> "The same, and every few nights you help a little less."
        }

    internal fun fits(age: Int) = age in months
}

private val movingBack = listOf(Soothe.HAND, Soothe.CLOSE, Soothe.FAR)

/** The plans that fit on [today] a baby whose age counts from [born], the usual one first. */
fun readyPlans(
    born: LocalDate,
    today: LocalDate,
): List<ReadyPlan> {
    val months = Period.between(born, today).toTotalMonths().toInt()
    return ReadyPlan.entries.filter { it.fits(months.coerceAtLeast(0)) }
}

/** This plan with the steps of [ready]. */
internal fun NightPlan.using(ready: ReadyPlan): NightPlan {
    val (first, then) = ready.steps
    return copy(ready = ready, firstStep = first, thenStep = then)
}

/** Whether the parents changed a step of the ready-made plan, which its guidance then no longer covers. */
internal val NightPlan.edited: Boolean
    get() {
        val moved = ready == ReadyPlan.BACK && firstStep in movingBack
        return ready != null && (thenStep != ready.steps.second || firstStep != ready.steps.first && !moved)
    }

/** This plan with its nights counted from [today], or on from [before] when it begins the same. */
internal fun NightPlan.countedFrom(
    before: NightPlan?,
    today: LocalDate,
): NightPlan {
    val same = before != null && before.ready == ready && before.firstStep == firstStep
    return copy(since = before?.since.takeIf { same } ?: today)
}

/** An answer to [PlanAsk]: its [label], and the [plan] it leaves. */
data class PlanAnswer(
    val label: String,
    val plan: NightPlan,
)

/** Something Today asks about the plan. Nothing changes until a parent answers. */
data class PlanAsk(
    val question: String,
    val detail: String,
    val yes: PlanAnswer,
    val no: PlanAnswer,
)

/**
 * What to ask at [now] about this plan for [baby], whose age counts from [born]: by day, about a ready-made plan
 * they have outgrown; in the morning, after three nights, whether to move back a little.
 */
fun NightPlan.asks(
    baby: String,
    born: LocalDate,
    now: LocalDateTime,
): PlanAsk? {
    val today = now.toLocalDate()
    val fitting = readyPlans(born, today)
    val offer = fitting.firstOrNull().takeIf { ready != null && ready !in fitting && nightOf(now) == null }
    val further = nextBack().takeIf { nightToRate(now) != null && nightsBy(today) >= NIGHTS_BEFORE_MOVING }
    return when {
        offer != null ->
            PlanAsk(
                "$baby is old enough for a new night plan",
                "${offer.label}: ${offer.says(baby)}",
                PlanAnswer("Use the new plan", using(offer).copy(since = today)),
                PlanAnswer("Keep ours", copy(ready = null)),
            )
        further != null ->
            PlanAsk(
                "Ready to move back a little?",
                "From tonight, ${cot.goingTo(further)}.",
                PlanAnswer("Yes", beginningWith(further).copy(since = today)),
                PlanAnswer("Not yet", copy(since = today)),
            )
        else -> null
    }
}

/** What the parents do differently once they go on to [step] when moving back. */
private fun Cot.goingTo(step: Soothe): String =
    when {
        step != Soothe.FAR -> "stay close without touching"
        this == Cot.BESIDE -> "leave a little more space between your bed and the cot"
        else -> "sit a little nearer the door"
    }

/** The first step after this one when moving back; null when there is none. */
private fun NightPlan.nextBack(): Soothe? =
    movingBack
        .getOrNull(movingBack.indexOf(firstStep) + 1)
        .takeIf { ready == ReadyPlan.BACK && firstStep in movingBack }

private fun NightPlan.nightsBy(today: LocalDate): Long = since?.let { ChronoUnit.DAYS.between(it, today) } ?: 0
