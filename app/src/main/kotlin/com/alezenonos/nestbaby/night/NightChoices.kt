package com.alezenonos.nestbaby.night

import com.alezenonos.nestbaby.reminders.stepTime
import java.time.LocalTime

/** The earliest and the latest the parents can change over, and what the form starts from. */
internal val FIRST_SWAP: LocalTime = LocalTime.of(22, 30)
internal val LAST_SWAP: LocalTime = LocalTime.of(6, 30)
internal val USUAL_SWAP: LocalTime = LocalTime.of(3, 0)

/** What the plan can begin with. */
internal val firstChoices = listOf(Soothe.HAND, Soothe.CLOSE, Soothe.SONG, Soothe.CUDDLE)

/** What can follow [first]: anything else. */
internal fun thenChoices(first: Soothe): List<Soothe> {
    val all = listOf(Soothe.CUDDLE, Soothe.MILK, Soothe.HAND, Soothe.SONG, Soothe.CLOSE)
    return all - first
}

/** The time to change over half an hour [up] or down from [from], kept within the night. */
internal fun stepSwap(
    from: LocalTime,
    up: Boolean,
): LocalTime {
    val last = if (up) LAST_SWAP else FIRST_SWAP
    return if (from == last) from else stepTime(from, up)
}

/** The plan the form starts from: the [saved] one, or a usual one with [me] on first. */
internal fun draftPlan(
    saved: NightPlan?,
    me: String,
    parents: List<String>,
): NightPlan {
    val swap = USUAL_SWAP.takeIf { parents.size > 1 }
    val plan = saved ?: NightPlan(me, swap, Soothe.HAND, Soothe.CUDDLE)
    return if (plan.firstOn in parents) plan else plan.copy(firstOn = me)
}

/** This plan with [step] first, and another second step if that was the same. */
internal fun NightPlan.beginningWith(step: Soothe): NightPlan =
    copy(firstStep = step, thenStep = if (thenStep == step) thenChoices(step).first() else thenStep)
