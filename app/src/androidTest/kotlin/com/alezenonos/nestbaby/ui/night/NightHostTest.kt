package com.alezenonos.nestbaby.ui.night

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.family.FamilyMember
import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.night.Cot
import com.alezenonos.nestbaby.night.NightPlan
import com.alezenonos.nestbaby.night.NightPlanRow
import com.alezenonos.nestbaby.night.NightPlans
import com.alezenonos.nestbaby.night.NightRatingRow
import com.alezenonos.nestbaby.night.NightTable
import com.alezenonos.nestbaby.night.NightVisit
import com.alezenonos.nestbaby.night.ReadyPlan
import com.alezenonos.nestbaby.night.Soothe
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.Executor

/** The night screen's taps, and setting the plan up, over a table in memory. */
@RunWith(AndroidJUnit4::class)
class NightHostTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val view =
        FamilyView(
            userId = "alex",
            familyId = "family",
            childId = "child",
            childName = "Mia",
            birthDate = LocalDate.now().minusMonths(8),
            isOwner = true,
            members = listOf(FamilyMember("alex", "Alex", "owner", null), FamilyMember("sam", "Sam", "parent", null)),
        )
    private val table = OnePlan()

    // Writes at once, so nothing has to be waited for.
    private val scope = CoroutineScope(Executor(Runnable::run).asCoroutineDispatcher())
    private val nights = NightPlans(table, MutableStateFlow(view), scope)
    private val at = LocalDateTime.of(2026, 12, 25, 2, 10)

    @Test
    fun theStepsLeadToASwapAndTheParentIsThenOff() {
        open()
        composeRule.onNodeWithText("Stay in bed. Rest a hand on Mia.").assertIsDisplayed()
        composeRule.onNodeWithText("Not working").performClick()
        composeRule.onNodeWithText("Pick Mia up. Cuddle until calm.").assertIsDisplayed()
        composeRule.onNodeWithText("Not working").performClick()
        composeRule.onNodeWithText("Wake Sam. Swap sides.").assertIsDisplayed()
        composeRule.onNodeWithText("We swapped").performClick()
        composeRule.onNodeWithText("You're off. Go back to sleep.").assertIsDisplayed()
        assertEquals("sam", table.row.value?.handedTo)
        composeRule.onNodeWithText("I'm getting up instead").performClick()
        composeRule.onNodeWithText("Stay in bed. Rest a hand on Mia.").assertIsDisplayed()
        assertEquals("alex", table.row.value?.handedTo)
    }

    @Test
    fun asleepIsTheEndAndCloseLeavesTheScreen() {
        val door = open()
        composeRule.onNodeWithText("Mia's asleep").performClick()
        composeRule.onNodeWithText("Well done. Go back to bed.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.onNodeWithText("Well done. Go back to bed.").assertDoesNotExist()
        assertTrue(door.visit.closed)
    }

    @Test
    fun threeQuestionsAndAChangedStepMakeAPlan() {
        var back = 0
        composeRule.setContent { NestBabyTheme { NightPlanHost(nights, view) { back++ } } }
        composeRule.onNodeWithText("Sam until 03:00, then Alex").performClick()
        composeRule.onNodeWithText("+").performScrollTo().performClick()
        composeRule.onNodeWithText("Next").performClick()
        composeRule.onNodeWithText("In another room").performClick()
        composeRule.onNodeWithText("Next").performClick()
        composeRule.onNodeWithText("Move back bit by bit").performClick()
        composeRule.onNodeWithText("Change a step").performScrollTo().performClick()
        composeRule.onNodeWithText("Hum or sing").performScrollTo().performClick()
        composeRule.onNodeWithText("Next").performClick()
        composeRule.onNodeWithText("Offer milk").performScrollTo().performClick()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.runOnIdle {
            val plan =
                NightPlan(
                    "sam",
                    LocalTime.of(3, 30),
                    Soothe.SONG,
                    Soothe.MILK,
                    ready = ReadyPlan.BACK,
                    cot = Cot.OWN_ROOM,
                    since = LocalDate.now(),
                )
            assertEquals(plan, nights.plan.value)
            assertEquals(1, back)
        }
    }

    @Test
    fun aReadyMadePlanIsSavedAsItIs() {
        composeRule.setContent { NestBabyTheme { NightPlanHost(nights, view) {} } }
        repeat(2) { composeRule.onNodeWithText("Next").performClick() }
        composeRule.onNodeWithText("Save").performClick()
        composeRule.runOnIdle {
            assertEquals(ReadyPlan.CLOSE, nights.plan.value?.ready)
            assertEquals(Soothe.HAND to Soothe.CUDDLE, nights.plan.value?.run { firstStep to thenStep })
        }
    }

    private fun open(): NightDoor {
        nights.save(NightPlan("alex", LocalTime.of(3, 0), Soothe.HAND, Soothe.CUDDLE))
        val door = NightDoor(NightVisit(at))
        val books = MutableStateFlow(Logbook(emptyList()))
        composeRule.setContent { NestBabyTheme { NightHost(door, nights, view, books) { at } } }
        return door
    }
}

/** A table with room for one plan. */
private class OnePlan : NightTable {
    val row = MutableStateFlow<NightPlanRow?>(null)

    override fun plan(childId: String): Flow<NightPlanRow?> = row

    override suspend fun insertPlan(row: NightPlanRow) {
        this.row.value = row
    }

    override suspend fun updatePlan(
        childId: String,
        changes: Map<String, String?>,
    ) {
        row.value = row.value?.copy(handedTo = changes["handed_to"], handedAt = changes["handed_at"])
    }

    override suspend fun deletePlan(childId: String) {
        row.value = null
    }

    override fun ratings(childId: String): Flow<List<NightRatingRow>> = flowOf(emptyList())

    override suspend fun saveRating(row: NightRatingRow) = Unit
}
