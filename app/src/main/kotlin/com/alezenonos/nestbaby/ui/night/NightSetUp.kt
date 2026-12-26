package com.alezenonos.nestbaby.ui.night

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.night.Cot
import com.alezenonos.nestbaby.night.NightPlan
import com.alezenonos.nestbaby.night.NightPlans
import com.alezenonos.nestbaby.night.ReadyPlan
import com.alezenonos.nestbaby.night.Soothe
import com.alezenonos.nestbaby.night.USUAL_SWAP
import com.alezenonos.nestbaby.night.beginningWith
import com.alezenonos.nestbaby.night.countedFrom
import com.alezenonos.nestbaby.night.draftPlan
import com.alezenonos.nestbaby.night.edited
import com.alezenonos.nestbaby.night.firstChoices
import com.alezenonos.nestbaby.night.pictureAt
import com.alezenonos.nestbaby.night.readyPlans
import com.alezenonos.nestbaby.night.shiftText
import com.alezenonos.nestbaby.night.stepSwap
import com.alezenonos.nestbaby.night.thenChoices
import com.alezenonos.nestbaby.night.using
import com.alezenonos.nestbaby.ui.FormScreen
import com.alezenonos.nestbaby.ui.SaveButton
import com.alezenonos.nestbaby.ui.currentTime
import com.alezenonos.nestbaby.ui.reminders.StepRow
import com.alezenonos.nestbaby.ui.theme.Accent
import com.alezenonos.nestbaby.ui.theme.CardFill
import com.alezenonos.nestbaby.ui.theme.Line
import com.alezenonos.nestbaby.ui.theme.Muted
import java.time.LocalDateTime

/** The questions of the night plan, one on each page; [FIRST] and [THEN] only for parents who change its steps. */
internal enum class NightQuestion { WHO, WHERE, PLAN, FIRST, THEN }

/** The questions for [view]'s family: none about turns for a parent alone, nor a plan to pick when none is [ready]. */
internal fun questionsFor(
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

/** Sets up the night plan of [view]'s family, one question at a time; [onBack] goes back to the Family tab. */
@Composable
internal fun NightPlanHost(
    nights: NightPlans,
    view: FamilyView,
    onBack: () -> Unit,
) {
    val saved by nights.plan.collectAsState()
    val today = currentTime(LocalDateTime::now, ticking = false).toLocalDate()
    val ready = readyPlans(view.ageFrom(today), today)
    var changing by rememberSaveable { mutableStateOf(false) }
    val questions = questionsFor(view, ready, changing)
    var page by rememberSaveable { mutableIntStateOf(0) }
    // What the parent has changed; until then the form follows the plan, which may still be on its way.
    var edited by rememberSaveable { mutableStateOf<NightPlan?>(null) }
    var trying by rememberSaveable { mutableStateOf(false) }
    val plan = edited ?: draftPlan(saved, view.userId, view.parentIds, ready)
    val back = { if (page > 0) page -= 1 else onBack() }
    BackHandler(onBack = back)
    val keep =
        KeptPlan(
            onStop = {
                nights.stop()
                onBack()
            },
            onSee = { trying = true },
        )
    NightSetUpScreen(
        SetUpPage(
            // A parent who leaves the family meanwhile takes the first question with them.
            questions[page.coerceAtMost(questions.lastIndex)],
            questions,
            ready,
            SetUpMoves(
                onBack = back,
                onNext = {
                    if (page < questions.lastIndex) {
                        page += 1
                    } else {
                        nights.save(plan.countedFrom(saved, today))
                        onBack()
                    }
                },
                onSteps = {
                    changing = true
                    page += 1
                },
            ),
            kept = keep.takeIf { saved != null && page == 0 },
        ),
        plan,
        view,
    ) { edited = it }
    if (trying) NightRehearsal(plan, view) { trying = false }
}

/** What the parents can do with a plan they already have: stop using it, and see its night screen. */
internal class KeptPlan(
    val onStop: () -> Unit,
    val onSee: () -> Unit,
)

/** Where a page of the form leads: [onSteps] goes on to change the steps of the plan. */
internal class SetUpMoves(
    val onBack: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onSteps: () -> Unit = {},
)

/** One [question] of the [questions]; [ready] are the plans to pick from, and [kept] is there with a plan already. */
internal class SetUpPage(
    val question: NightQuestion,
    val questions: List<NightQuestion>,
    val ready: List<ReadyPlan>,
    val moves: SetUpMoves = SetUpMoves(),
    val kept: KeptPlan? = null,
)

/** The question on [page], answered as in [plan]. */
@Composable
internal fun NightSetUpScreen(
    page: SetUpPage,
    plan: NightPlan,
    view: FamilyView,
    onChange: (NightPlan) -> Unit,
) {
    val question = page.question
    val questions = page.questions
    FormScreen(
        title = "Night plan",
        onBack = page.moves.onBack,
        bottom = { SaveButton(if (question == questions.last()) "Save" else "Next", onClick = page.moves.onNext) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${questions.indexOf(question) + 1} of ${questions.size}", color = Muted, fontSize = 14.sp)
            Text(question.asks(view.childName), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        }
        when (question) {
            NightQuestion.WHO -> WhoIsOn(plan, view, onChange)
            NightQuestion.WHERE -> WhereTheCotIs(plan, view, onChange)
            NightQuestion.PLAN -> PlansToPick(page, plan, view, onChange)
            NightQuestion.FIRST ->
                Steps(plan.firstChoices(), plan.firstStep, plan.cot) { onChange(plan.beginningWith(it)) }
            NightQuestion.THEN ->
                Steps(thenChoices(plan.firstStep), plan.thenStep, plan.cot) { onChange(plan.copy(thenStep = it)) }
        }
        if (question == NightQuestion.THEN && view.otherParent != null) {
            Text("Swapping turns is always the last step.", color = Muted)
        }
        page.kept?.let {
            Column {
                TextButton(onClick = it.onSee) { Text("See the night screen", fontSize = 16.sp) }
                TextButton(onClick = it.onStop) { Text("Stop using the night plan", fontSize = 16.sp) }
            }
        }
    }
}

private fun NightQuestion.asks(baby: String) =
    when (this) {
        NightQuestion.WHO -> "Who's on at night?"
        NightQuestion.WHERE -> "Where does $baby sleep?"
        NightQuestion.PLAN -> "A plan for $baby's age"
        NightQuestion.FIRST -> "When $baby wakes, first…"
        NightQuestion.THEN -> "If that's not working…"
    }

/** Who is on: each parent first or all night, and the time they change over. */
@Composable
private fun WhoIsOn(
    plan: NightPlan,
    view: FamilyView,
    onChange: (NightPlan) -> Unit,
) {
    // Kept while "all night" is picked, for a parent who goes back to sharing.
    var swap by rememberSaveable { mutableStateOf(plan.swapAt ?: USUAL_SWAP) }
    val parents = view.parentIds
    Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        listOf(swap, null).forEach { until ->
            parents.forEach { first ->
                val second = parents.first { it != first }
                val picked = plan.firstOn == first && (plan.swapAt == null) == (until == null)
                Option(picked, { onChange(plan.copy(firstOn = first, swapAt = until)) }) {
                    OptionText(shiftText(view.nameOf(first), view.nameOf(second), until))
                }
            }
        }
    }
    if (plan.swapAt != null) {
        StepRow("Change over at", swap.toString()) { up ->
            swap = stepSwap(swap, up)
            onChange(plan.copy(swapAt = swap))
        }
    }
}

/** Where the baby sleeps: the plan is the same, its words and drawings follow. */
@Composable
private fun WhereTheCotIs(
    plan: NightPlan,
    view: FamilyView,
    onChange: (NightPlan) -> Unit,
) {
    Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Cot.entries.forEach { cot ->
            Option(plan.cot == cot, { onChange(plan.copy(cot = cot)) }) { OptionText(cot.label) }
        }
    }
    Text(
        "For at least the first 6 months, ${view.childName} is safest sleeping in the same room as you, " +
            "in a cot of their own and on their back.",
        color = Muted,
    )
}

/** The ready-made plans for the baby's age, what the picked one does, and what nobody has checked. */
@Composable
private fun PlansToPick(
    page: SetUpPage,
    plan: NightPlan,
    view: FamilyView,
    onChange: (NightPlan) -> Unit,
) {
    val baby = view.childName
    // One the baby has outgrown stays pickable while the parents still use it.
    val outgrown = listOfNotNull(plan.ready).filterNot { it in page.ready }
    Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        (page.ready + outgrown).forEach { ready ->
            Option(plan.ready == ready, { onChange(plan.using(ready)) }) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(ready.label, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(ready.says(baby), color = Muted)
                }
            }
        }
    }
    val about =
        when {
            plan.ready == null -> "You are using your own plan."
            plan.edited -> "Changed by you, so the advice behind it no longer covers it."
            else -> plan.ready.guidance
        }
    Text(about)
    view.early?.takeIf { it.corrected }?.let {
        Text("$baby was born early, so until ${dateText(it.until)} these plans go by the age from the due date.")
    }
    if (NightQuestion.FIRST !in page.questions) {
        TextButton(onClick = page.moves.onSteps) { Text("Change a step", fontSize = 16.sp) }
    }
    Text(
        "No health professional has checked these plans for this app. If you are worried about $baby's sleep, " +
            "ask your doctor or nurse.",
        color = Muted,
        fontSize = 14.sp,
    )
}

/** The drawings to pick a step by, two in a row. */
@Composable
private fun Steps(
    choices: List<Soothe>,
    selected: Soothe,
    cot: Cot,
    onPick: (Soothe) -> Unit,
) {
    Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        choices.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { soothe ->
                    Option(soothe == selected, { onPick(soothe) }, Modifier.weight(1f)) {
                        Column {
                            Image(
                                painterResource(soothe.pictureAt(cot).drawable),
                                contentDescription = null,
                                modifier = Modifier.fillMaxWidth().aspectRatio(PICTURE_SHAPE),
                            )
                            Text(
                                soothe.label,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionText(text: String) {
    Text(
        text,
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth().padding(16.dp),
    )
}

/** A card that is picked by tapping it. */
@Composable
internal fun Option(
    picked: Boolean,
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier.clip(shape).selectable(picked, role = Role.RadioButton, onClick = onPick),
        shape = shape,
        color = CardFill,
        border = if (picked) BorderStroke(3.dp, Accent) else BorderStroke(1.dp, Line),
        content = content,
    )
}
