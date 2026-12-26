package com.alezenonos.nestbaby.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime

/** Issue 151: going back from the Growth form dropped what was typed without asking. */
@RunWith(AndroidJUnit4::class)
class GrowthFormTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val now = LocalDateTime.of(2026, 12, 21, 12, 0)
    private var left = 0

    @Test
    fun backAsksBeforeDroppingATypedWeight() {
        show(null)
        composeRule.onNodeWithText("Weight", substring = true).performTextInput("5.2")
        phoneBack()
        assertEquals(0, left)
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.onNodeWithText("5.2").assertExists()
        composeRule.onNodeWithContentDescription("Back").performClick()
        assertEquals(0, left)
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.runOnIdle { assertEquals(1, left) }
    }

    @Test
    fun backLeavesAtOnceWhenNothingChanged() {
        show(null)
        phoneBack()
        assertEquals(1, left)
    }

    @Test
    fun backLeavesAtOnceFromAnEntryOpenedToEditAndNotChanged() {
        show(Entry.Growth(now.minusDays(1), YOU, grams = 5240))
        phoneBack()
        assertEquals(1, left)
    }

    private fun show(entry: Entry.Growth?) =
        composeRule.setContent {
            NestBabyTheme { GrowthFormScreen(entry, now, LocalDate.of(2026, 10, 1), { left++ }) {} }
        }

    private fun phoneBack() {
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }
}
