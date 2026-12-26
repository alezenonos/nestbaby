package com.alezenonos.nestbaby.night

import com.alezenonos.nestbaby.family.FamilyView

/** The questions of the night plan, one on each page; [FIRST] and [THEN] only for parents who change its steps. */
enum class NightQuestion { WHO, WHERE, PLAN, FIRST, THEN }

/** The questions for [view]'s family: none about turns for a parent alone, nor a plan to pick when none is [ready]. */
fun questionsFor(
    view: FamilyView,
    ready: List<ReadyPlan>,
    changing: Boolean,
): List<NightQuestion> =
    NightQuestion.entries.filter {
        when (it) {
            NightQuestion.WHO -> view.otherParent != null
            NightQuestion.WHERE -> true
            NightQuestion.PLAN -> ready.isNotEmpty()
            NightQuestion.FIRST, NightQuestion.THEN -> changing || ready.isEmpty()
        }
    }
