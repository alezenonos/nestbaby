package com.alezenonos.nestbaby.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** A date typed into the calendar goes year first, as the app writes dates. The test phone is in US English. */
@RunWith(AndroidJUnit4::class)
class DateDialogTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun aDateIsTypedYearFirst() {
        var picked: LocalDate? = null
        composeRule.setContent {
            NestBabyTheme {
                DateDialog(LocalDate.of(2026, 12, 18), LocalDate.MIN..LocalDate.MAX, onDismiss = {}) { picked = it }
            }
        }
        composeRule.onNodeWithContentDescription("Switch to text input mode").performClick()
        // The field's label tells a screen reader the order to type in.
        composeRule
            .onNodeWithContentDescription("YYYY-MM-DD", substring = true, useUnmergedTree = true)
            .assertExists()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("20260201")
        composeRule.onNodeWithText("Next").performClick()
        composeRule.runOnIdle { assertEquals(LocalDate.of(2026, 2, 1), picked) }
    }
}
