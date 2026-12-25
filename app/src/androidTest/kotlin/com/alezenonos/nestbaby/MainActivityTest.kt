package com.alezenonos.nestbaby

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Launches the real app on a device, logs through the + sheet, and opens and deletes an entry. */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun launchShowsToday() {
        composeRule.onNodeWithText("Latest").assertIsDisplayed()
    }

    @Test
    fun aLoggedNappyShowsInLatest() {
        composeRule.onNodeWithContentDescription("Log something").performClick()
        composeRule.onNodeWithContentDescription("Open the nappy form").performClick()
        composeRule.onNodeWithText("Dry").performClick()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithText("Nappy · dry").assertIsDisplayed()
    }

    // Issue 106: only the small switch reacted, not the words beside it.
    @Test
    fun tappingTheWordsNappyRashTurnsItOn() {
        composeRule.onNodeWithContentDescription("Log something").performClick()
        composeRule.onNodeWithContentDescription("Open the nappy form").performClick()
        composeRule
            .onNodeWithText("Nappy rash")
            .assertIsOff()
            .performClick()
            .assertIsOn()
    }

    // Issue 104: 25 typed for 2.5 was saved without a word.
    @Test
    fun `C3_anUnusualDoseIsAskedAboutAndSavedOnceConfirmed`() {
        composeRule.onNodeWithContentDescription("Log something").performClick()
        composeRule.onNodeWithText("Medicine").performScrollTo().performClick()
        composeRule.onNodeWithText("Name").performTextInput("Calpol test")
        composeRule.onNodeWithText("Amount").performTextInput("25")
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithText("25 ml is a lot. Is that right?").assertIsDisplayed()
        composeRule.onNodeWithText("Change it").performClick()
        composeRule.onNodeWithText("Medicine · Calpol test").assertDoesNotExist()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithText("Yes, save").performClick()
        composeRule.onNodeWithText("Medicine · Calpol test").assertIsDisplayed()
        composeRule.onNodeWithText("25 ml").assertIsDisplayed()
    }

    @Test
    fun aHalfFilledMedicineFormSurvivesRotation() {
        composeRule.onNodeWithContentDescription("Log something").performClick()
        composeRule.onNodeWithText("Medicine").performScrollTo().performClick()
        composeRule.onNodeWithText("Name").performTextInput("Calpol test")
        composeRule.onNodeWithText("Amount").performTextInput("2,5")
        composeRule.activityRule.scenario.recreate()
        composeRule.onNodeWithText("Calpol test").assertIsDisplayed()
        composeRule.onNodeWithText("2,5").assertIsDisplayed()
    }

    @Test
    fun `C3_aLoggedMedicineShowsWhatWasTypedAndCanBeDeleted`() {
        composeRule.onNodeWithContentDescription("Log something").performClick()
        composeRule.onNodeWithText("Medicine").performScrollTo().performClick()
        composeRule.onNodeWithText("Name").performTextInput("Calpol test")
        composeRule.onNodeWithText("Amount").performTextInput("2,5")
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithText("Medicine · Calpol test").assertIsDisplayed()
        composeRule.onNodeWithText("Medicine · Calpol test").performClick()
        composeRule.onNodeWithText("2.5 ml").assertIsDisplayed()
        composeRule.onNodeWithText("Logged by You").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Delete this entry? This removes it for everyone in the family.").assertIsDisplayed()
        composeRule.onNode(hasText("Delete") and hasAnyAncestor(isDialog())).performClick()
        composeRule.onNodeWithText("Medicine · Calpol test").assertDoesNotExist()
    }
}
