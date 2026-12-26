package com.alezenonos.nestbaby.ui.night

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.alezenonos.nestbaby.family.FamilyMember
import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.logbook.sampleLogbook
import com.alezenonos.nestbaby.night.Effort
import com.alezenonos.nestbaby.night.Night
import com.alezenonos.nestbaby.night.NightPlan
import com.alezenonos.nestbaby.night.NightSays
import com.alezenonos.nestbaby.night.NightStage
import com.alezenonos.nestbaby.night.Soothe
import com.alezenonos.nestbaby.night.offDuty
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
private val plan = NightPlan("alex", LocalTime.of(3, 0), Soothe.HAND, Soothe.CUDDLE)
private val night = Night("Mia", plan, LocalTime.of(3, 0), "Sam", "Last fed 20:40, 240 ml")
private val awake = LocalDateTime.of(2026, 12, 18, 2, 31)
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

/** The large button stays on a small phone with large text; the instruction scrolls. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 320, heightDp = 568, fontScale = 1.5f)
@Composable
fun NightLargeTextScreenshot() = AtNight(night.says(NightStage.SWAP, awake))

@Composable
private fun SetUp(
    question: NightQuestion,
    family: FamilyView = view("Alex", "Sam"),
    questions: List<NightQuestion> = NightQuestion.entries,
    kept: KeptPlan? = null,
    dark: Boolean = false,
) = NestBabyTheme(dark) {
    FullScreen { NightSetUpScreen(SetUpPage(question, questions, kept = kept), plan, family) {} }
}

@PreviewTest
@Preview(showBackground = true, backgroundColor = DAY, widthDp = 390, heightDp = 780)
@Composable
fun NightPlanWhoScreenshot() = SetUp(NightQuestion.WHO, kept = KeptPlan({}, {}))

@PreviewTest
@Preview(showBackground = true, backgroundColor = DAY, widthDp = 390, heightDp = 780)
@Composable
fun NightPlanFirstScreenshot() = SetUp(NightQuestion.FIRST)

@PreviewTest
@Preview(showBackground = true, backgroundColor = DAY, widthDp = 390, heightDp = 780)
@Composable
fun NightPlanThenScreenshot() = SetUp(NightQuestion.THEN)

/** A parent alone has two questions, and nobody to swap with. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 780)
@Composable
fun NightPlanAloneScreenshot() =
    SetUp(NightQuestion.THEN, view("Alex"), NightQuestion.entries - NightQuestion.WHO, dark = true)

@Composable
private fun Morning(
    answers: Map<LocalDate, Effort>,
    dark: Boolean = false,
) = NestBabyTheme(dark) {
    FullScreen { TodayScreen(Shown(morning, sampleLogbook(morning), nights = NightAnswers(answers)), FeedCardActions({}, {}, {}), {}) }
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

private fun week(): Map<LocalDate, Effort> {
    val efforts = listOf(Effort.HARD, Effort.HARD, Effort.HARD, Effort.SOME, Effort.HARD, Effort.SOME)
    return efforts.withIndex().associate { (place, effort) -> LocalDate.of(2026, 12, 11 + place) to effort }
}
