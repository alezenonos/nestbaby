package com.alezenonos.nestbaby.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/**
 * Greek typed into the app comes back as typed, accents and capitals included: a medicine's name on
 * Today and the Timeline, and a memory's title and note on Memories. The app's own words are English.
 */
@RunWith(AndroidJUnit4::class)
class GreekTextTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val now = LocalDateTime.of(2026, 12, 22, 9, 0)

    @Test
    fun aMedicineNamedInGreekShowsAsTyped() {
        composeRule.setContent { NestBabyApp(clock = { now }, ticking = false) }
        composeRule.onNodeWithContentDescription("Log something").performClick()
        composeRule.onNodeWithText("Medicine").performScrollTo().performClick()
        composeRule.onNodeWithText("Name").performTextInput(MEDICINE)
        composeRule.onNodeWithText("Amount").performTextInput("2.5")
        composeRule.onNodeWithText("Save").performClick()

        shows("Medicine · $MEDICINE")
        composeRule.onNodeWithText("Timeline").performClick()
        shows("Medicine · $MEDICINE")
    }

    @Test
    fun aMemoryWrittenInGreekShowsItsTitleAndNoteAsTyped() {
        composeRule.setContent { NestBabyApp(clock = { now }, ticking = false) }
        composeRule.onNodeWithContentDescription("Log something").performClick()
        composeRule.onNodeWithText("Memory").performScrollTo().performClick()
        composeRule.onNodeWithText("Title").performTextInput(TITLE)
        composeRule.onNodeWithText("Note (optional)").performTextInput(NOTE)
        composeRule.onNodeWithText("Save").performClick()

        // "Memories" is also a card on Today; the tab comes after it.
        composeRule.onAllNodesWithText("Memories").onLast().performClick()
        shows(TITLE)
        shows(NOTE)
    }

    private fun shows(text: String) {
        val found = composeRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes()
        assertTrue("\"$text\" is not on screen", found.isNotEmpty())
        composeRule.onAllNodesWithText(text, substring = true)[0].assertIsDisplayed()
    }

    private companion object {
        const val MEDICINE = "Παρακεταμόλη"
        const val TITLE = "Πρώτο χαμόγελο"
        const val NOTE = "Γέλασε στη γιαγιά: «ΑΓΑΠΗ μου», ώρα 9."
    }
}
