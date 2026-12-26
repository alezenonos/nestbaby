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
import com.alezenonos.nestbaby.night.NightPlan
import com.alezenonos.nestbaby.night.NightPlans
import com.alezenonos.nestbaby.night.Soothe
import com.alezenonos.nestbaby.night.USUAL_SWAP
import com.alezenonos.nestbaby.night.beginningWith
import com.alezenonos.nestbaby.night.draftPlan
import com.alezenonos.nestbaby.night.firstChoices
import com.alezenonos.nestbaby.night.picture
import com.alezenonos.nestbaby.night.shiftText
import com.alezenonos.nestbaby.night.stepSwap
import com.alezenonos.nestbaby.night.thenChoices
import com.alezenonos.nestbaby.ui.FormScreen
import com.alezenonos.nestbaby.ui.SaveButton
import com.alezenonos.nestbaby.ui.reminders.StepRow
import com.alezenonos.nestbaby.ui.theme.Accent
import com.alezenonos.nestbaby.ui.theme.CardFill
import com.alezenonos.nestbaby.ui.theme.Line
import com.alezenonos.nestbaby.ui.theme.Muted

/** The questions of the night plan, one on each page. */
internal enum class NightQuestion { WHO, FIRST, THEN }

/** Sets up the night plan of [view]'s family, one question at a time; [onBack] goes back to the Family tab. */
@Composable
internal fun NightPlanHost(
    nights: NightPlans,
    view: FamilyView,
    onBack: () -> Unit,
) {
    val saved by nights.plan.collectAsState()
    val questions = if (view.otherParent == null) NightQuestion.entries - NightQuestion.WHO else NightQuestion.entries
    var page by rememberSaveable { mutableIntStateOf(0) }
    // What the parent has changed; until then the form follows the plan, which may still be on its way.
    var edited by rememberSaveable { mutableStateOf<NightPlan?>(null) }
    var trying by rememberSaveable { mutableStateOf(false) }
    val plan = edited ?: draftPlan(saved, view.userId, view.parentIds)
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
            onBack = back,
            onNext = {
                if (page < questions.lastIndex) {
                    page += 1
                } else {
                    nights.save(plan)
                    onBack()
                }
            },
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

/** One [question] of the [questions], and where it leads; [kept] when there is a plan already. */
internal class SetUpPage(
    val question: NightQuestion,
    val questions: List<NightQuestion>,
    val onBack: () -> Unit = {},
    val onNext: () -> Unit = {},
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
        onBack = page.onBack,
        bottom = { SaveButton(if (question == questions.last()) "Save" else "Next", onClick = page.onNext) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${questions.indexOf(question) + 1} of ${questions.size}", color = Muted, fontSize = 14.sp)
            Text(question.asks(view.childName), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        }
        when (question) {
            NightQuestion.WHO -> WhoIsOn(plan, view, onChange)
            NightQuestion.FIRST ->
                Steps(firstChoices, plan.firstStep) { onChange(plan.beginningWith(it)) }
            NightQuestion.THEN ->
                Steps(thenChoices(plan.firstStep), plan.thenStep) { onChange(plan.copy(thenStep = it)) }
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
                    Text(
                        shiftText(view.nameOf(first), view.nameOf(second), until),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                    )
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

/** The drawings to pick a step by, two in a row. */
@Composable
private fun Steps(
    choices: List<Soothe>,
    selected: Soothe,
    onPick: (Soothe) -> Unit,
) {
    Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        choices.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { soothe ->
                    Option(soothe == selected, { onPick(soothe) }, Modifier.weight(1f)) {
                        Column {
                            Image(
                                painterResource(soothe.picture.drawable),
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
