package com.alezenonos.nestbaby.night

import com.alezenonos.nestbaby.logbook.timeText
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

private const val START_AGAIN_AFTER_MINUTES = 30L

/** Where a parent is in the plan. It moves only when they tap. */
enum class NightStage { FIRST, THEN, SWAP, ASLEEP }

/** The drawings of the night screen. */
enum class NightPicture { HAND, CLOSE, FAR, SONG, BED_HAND, BED_CLOSE, BED_FAR, BED_SONG, CUDDLE, MILK, SWAP, SLEEP }

/** What a button of the night screen does. */
sealed interface NightTap {
    /** Shows [stage] next. */
    data class Go(
        val stage: NightStage,
    ) : NightTap

    /** The other parent is on from now. */
    data object Swapped : NightTap

    /** This parent is on from now. */
    data object TakeOver : NightTap
}

data class NightButton(
    val label: String,
    val tap: NightTap,
)

/** One night screen: a [picture] and one [instruction], a large [main] button, a [quiet] one and small print. */
data class NightSays(
    val top: String,
    val picture: NightPicture,
    val instruction: String,
    val main: NightButton?,
    val quiet: NightButton?,
    val note: String?,
)

/**
 * The turn of the parent holding this phone, [until] when, with the [other] parent to swap with (null when
 * there is none) and the [baby]'s name. [lastFed] is in small print, for a parent wondering about hunger.
 */
data class Night(
    val baby: String,
    val plan: NightPlan,
    val until: LocalTime,
    val other: String?,
    val lastFed: String?,
) {
    /** The one thing to do at [stage]. */
    fun says(
        stage: NightStage,
        now: LocalDateTime,
    ): NightSays =
        when (stage) {
            NightStage.FIRST ->
                step(plan.firstStep, asleep, NightStage.THEN)
            NightStage.THEN -> {
                // Calm in their arms is not asleep in the cot, so a first step at the cot comes next.
                val calm = NightButton("$baby's calm", NightTap.Go(NightStage.FIRST))
                val settled = plan.thenStep.inTheCot || !plan.firstStep.inTheCot
                step(plan.thenStep, if (settled) asleep else calm, NightStage.SWAP)
            }
            NightStage.SWAP -> lastStep()
            NightStage.ASLEEP ->
                NightSays(
                    timeText(now),
                    NightPicture.SLEEP,
                    "Well done. Go back to bed.",
                    NightButton("$baby woke again", NightTap.Go(NightStage.FIRST)),
                    null,
                    "The screen goes dark by itself.",
                )
        }

    private val asleep get() = NightButton("$baby's asleep", NightTap.Go(NightStage.ASLEEP))

    private fun step(
        soothe: Soothe,
        main: NightButton,
        next: NightStage,
    ) = NightSays(
        "You're on until $until",
        soothe.pictureAt(plan.cot),
        instruction(soothe),
        main,
        NightButton("Not working", NightTap.Go(next)),
        listOfNotNull(lastFed, backInTheCot.takeUnless { soothe.inTheCot }).joinToString("\n").ifEmpty { null },
    )

    /** For a parent with the baby in their arms: nobody should fall asleep so. */
    private val backInTheCot
        get() =
            when (plan.cot) {
                Cot.BESIDE -> "Put $baby back in the cot before you lie down."
                Cot.OWN_ROOM -> "Getting sleepy? Put $baby down first."
            }

    private fun instruction(soothe: Soothe): String {
        val bed = plan.cot == Cot.BESIDE
        val offer = "Offer $baby some milk."
        val place = if (bed) "Stay in bed." else "Sit by the cot."
        return when (soothe) {
            Soothe.HAND -> "$place Rest a hand on $baby."
            Soothe.CLOSE -> "$place No touching."
            Soothe.FAR -> "${if (bed) place else "Sit nearer the door."} Just be there."
            Soothe.SONG -> "$place Hum or sing."
            Soothe.CUDDLE -> "Pick $baby up. Cuddle until calm."
            Soothe.MILK -> if (plan.firstStep == soothe) "Hungry? Feed $baby, lights low." else offer
        }
    }

    private fun lastStep(): NightSays {
        val again = NightTap.Go(NightStage.FIRST)
        val alone = other == null
        val swap = if (plan.cot == Cot.BESIDE) "Swap sides." else "Swap."
        return NightSays(
            "You've done enough",
            if (alone) NightPicture.SLEEP else NightPicture.SWAP,
            if (alone) "Lay $baby in the cot. Take a short break." else "Wake $other. $swap",
            if (alone) NightButton("Start again", again) else NightButton("We swapped", NightTap.Swapped),
            if (alone) null else NightButton("Try again from the start", again),
            "Seems ill or in pain? Stop the plan and get help.",
        )
    }
}

/** What the parent who is off sees while [on] is up. */
fun offDuty(on: String): NightSays =
    NightSays(
        "$on is on",
        NightPicture.SLEEP,
        "You're off. Go back to sleep.",
        null,
        NightButton("I'm getting up instead", NightTap.TakeOver),
        "This phone stays quiet.",
    )

/**
 * Where the screen opens at [now] when it was last used at [last]: from the start after the baby slept, or when
 * nobody tapped for half an hour, as this is then another waking.
 */
fun NightStage.reopened(
    last: LocalDateTime,
    now: LocalDateTime,
): NightStage {
    val another = Duration.between(last, now).toMinutes() >= START_AGAIN_AFTER_MINUTES
    return if (this == NightStage.ASLEEP || another) NightStage.FIRST else this
}

private val Soothe.inTheCot get() = this != Soothe.CUDDLE && this != Soothe.MILK

/** The drawing of this step where the cot is. */
internal fun Soothe.pictureAt(cot: Cot): NightPicture {
    val bed = cot == Cot.BESIDE
    return when (this) {
        Soothe.HAND -> if (bed) NightPicture.BED_HAND else NightPicture.HAND
        Soothe.CLOSE -> if (bed) NightPicture.BED_CLOSE else NightPicture.CLOSE
        Soothe.FAR -> if (bed) NightPicture.BED_FAR else NightPicture.FAR
        Soothe.SONG -> if (bed) NightPicture.BED_SONG else NightPicture.SONG
        Soothe.CUDDLE -> NightPicture.CUDDLE
        Soothe.MILK -> NightPicture.MILK
    }
}
