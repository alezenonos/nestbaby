package com.alezenonos.nestbaby.ui.night

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.alezenonos.nestbaby.family.FamilyMember
import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.logbook.BornEarly
import com.alezenonos.nestbaby.logbook.sampleLogbook
import com.alezenonos.nestbaby.night.Cot
import com.alezenonos.nestbaby.night.Effort
import com.alezenonos.nestbaby.night.Night
import com.alezenonos.nestbaby.night.NightPicture
import com.alezenonos.nestbaby.night.NightPlan
import com.alezenonos.nestbaby.night.NightQuestion
import com.alezenonos.nestbaby.night.NightSays
import com.alezenonos.nestbaby.night.NightStage
import com.alezenonos.nestbaby.night.PlanAsk
import com.alezenonos.nestbaby.night.ReadyPlan
import com.alezenonos.nestbaby.night.Soothe
import com.alezenonos.nestbaby.night.asks
import com.alezenonos.nestbaby.night.offDuty
import com.alezenonos.nestbaby.night.questionsFor
import com.alezenonos.nestbaby.night.using
import com.alezenonos.nestbaby.ui.FeedCardActions
import com.alezenonos.nestbaby.ui.FullScreen
import com.alezenonos.nestbaby.ui.NightAnswers
import com.alezenonos.nestbaby.ui.Shown
import com.alezenonos.nestbaby.ui.TodayScreen
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private const val NIGHT = 0xFF14120F
private const val DAY = 0xFFFAF7F2
private const val EARLY_WEEKS = 5L
private val plan = NightPlan("alex", LocalTime.of(3, 0), Soothe.HAND, Soothe.CUDDLE, cot = Cot.OWN_ROOM)
private val night = Night("Mia", plan, LocalTime.of(3, 0), "Sam", "Last fed 20:40, 240 ml")
private val inBed = night.copy(plan = plan.copy(cot = Cot.BESIDE))
private val awake = LocalDateTime.of(2026, 12, 18, 2, 31)
private val born = LocalDate.of(2026, 4, 16)
private val morning = LocalDateTime.of(2026, 12, 18, 8, 10)

private fun view(vararg parents: String) =
    FamilyView(
        userId = "alex",
        familyId = "family",
        childId = "child",
        childName = "Mia",
        birthDate = LocalDate.of(2026, 10, 16),
        isOwner = true,
        members = parents.map { FamilyMember(it.lowercase(), it, "parent", null) },
    )

@Composable
private fun AtNight(says: NightSays) = NestBabyTheme(dark = true) { FullScreen { NightScreen(says, {}, {}) } }

/** Design, Night plan: one picture, one instruction, one large button. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 780)
@Composable
fun NightFirstScreenshot() = AtNight(night.says(NightStage.FIRST, awake))

@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 780)
@Composable
fun NightThenScreenshot() = AtNight(night.says(NightStage.THEN, awake))

@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 780)
@Composable
fun NightSwapScreenshot() = AtNight(night.says(NightStage.SWAP, awake))

@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 780)
@Composable
fun NightAsleepScreenshot() = AtNight(night.says(NightStage.ASLEEP, awake))

@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 780)
@Composable
fun NightOffScreenshot() = AtNight(offDuty("Sam"))

/** With the cot by the bed the parent stays in bed. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 780)
@Composable
fun NightInBedScreenshot() = AtNight(inBed.says(NightStage.FIRST, awake))

/** The drawings no other screenshot has. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 700)
@Composable
fun NightDrawingsScreenshot() =
    NestBabyTheme(dark = true) {
        Column {
            listOf(NightPicture.BED_CLOSE, NightPicture.BED_FAR, NightPicture.BED_SONG, NightPicture.FAR).forEach {
                Image(painterResource(it.drawable), contentDescription = null, modifier = Modifier.height(170.dp))
            }
        }
    }

/** The large button stays on a small phone with large text; the instruction scrolls. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 320, heightDp = 568, fontScale = 1.5f)
@Composable
fun NightLargeTextScreenshot() = AtNight(night.says(NightStage.SWAP, awake))

private fun page(
    question: NightQuestion,
    family: FamilyView,
    kept: KeptPlan?,
): SetUpPage {
    val ready = listOf(ReadyPlan.CLOSE, ReadyPlan.CLOSE_MILK, ReadyPlan.BACK)
    val changing = question == NightQuestion.FIRST || question == NightQuestion.THEN
    return SetUpPage(question, questionsFor(family, ready, changing), ready, kept = kept)
}

@Composable
private fun SetUp(
    question: NightQuestion,
    family: FamilyView = view("Alex", "Sam"),
    shown: NightPlan = plan.using(ReadyPlan.CLOSE),
    kept: KeptPlan? = null,
    dark: Boolean = false,
) = NestBabyTheme(dark) {
    FullScreen { NightSetUpScreen(page(question, family, kept), shown, family) {} }
}

@PreviewTest
@Preview(showBackground = true, backgroundColor = DAY, widthDp = 390, heightDp = 780)
@Composable
fun NightPlanWhoScreenshot() = SetUp(NightQuestion.WHO, kept = KeptPlan({}, {}))

@PreviewTest
@Preview(showBackground = true, backgroundColor = DAY, widthDp = 390, heightDp = 780)
@Composable
fun NightPlanWhereScreenshot() = SetUp(NightQuestion.WHERE)

@PreviewTest
@Preview(showBackground = true, backgroundColor = DAY, widthDp = 390, heightDp = 780)
@Composable
fun NightPlanReadyScreenshot() = SetUp(NightQuestion.PLAN)

/** Five weeks early: the plans go by the age from the due date for a year. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = DAY, widthDp = 390, heightDp = 780)
@Composable
fun NightPlanBornEarlyScreenshot() {
    val family = view("Alex", "Sam")
    val due = family.birthDate.plusWeeks(EARLY_WEEKS)
    SetUp(NightQuestion.PLAN, family.copy(early = BornEarly(family.birthDate, due)))
}

/** A changed plan says the advice no longer covers it. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 780)
@Composable
fun NightPlanEditedScreenshot() =
    SetUp(NightQuestion.PLAN, shown = plan.using(ReadyPlan.BACK).copy(thenStep = Soothe.SONG), dark = true)

@PreviewTest
@Preview(showBackground = true, backgroundColor = DAY, widthDp = 390, heightDp = 780)
@Composable
fun NightPlanFirstScreenshot() = SetUp(NightQuestion.FIRST)

@PreviewTest
@Preview(showBackground = true, backgroundColor = DAY, widthDp = 390, heightDp = 780)
@Composable
fun NightPlanThenScreenshot() = SetUp(NightQuestion.THEN)

/** A parent alone has nobody to swap with, and no question about turns. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 780)
@Composable
fun NightPlanAloneScreenshot() =
    SetUp(NightQuestion.THEN, view("Alex"), dark = true)

@Composable
private fun Morning(
    answers: Map<LocalDate, Effort>,
    dark: Boolean = false,
    ask: PlanAsk? = null,
) = NestBabyTheme(dark) {
    val nights = NightAnswers(answers, ask = ask)
    FullScreen { TodayScreen(Shown(morning, sampleLogbook(morning), nights = nights), FeedCardActions({}, {}, {}), {}) }
}

/** Design, Night plan: Today asks once in the morning, over the nights before. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = DAY, widthDp = 390, heightDp = 844)
@Composable
fun NightMorningScreenshot() = Morning(week())

@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 844)
@Composable
fun NightMorningAnsweredScreenshot() = Morning(week() + (morning.toLocalDate().minusDays(1) to Effort.EASY), dark = true)

/** Moving back is asked about, never done by itself. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = DAY, widthDp = 390, heightDp = 844)
@Composable
fun NightMoveBackScreenshot() =
    Morning(week(), ask = plan.using(ReadyPlan.BACK).copy(since = LocalDate.of(2026, 12, 15)).asks("Mia", born, morning))

@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 844)
@Composable
fun NightOutgrownScreenshot() =
    Morning(week(), dark = true, ask = plan.using(ReadyPlan.SHARE).asks("Mia", born, morning))

private fun week(): Map<LocalDate, Effort> {
    val efforts = listOf(Effort.HARD, Effort.HARD, Effort.HARD, Effort.SOME, Effort.HARD, Effort.SOME)
    return efforts.withIndex().associate { (place, effort) -> LocalDate.of(2026, 12, 11 + place) to effort }
}
