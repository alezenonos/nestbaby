package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/**
 * The + sheet on a screen too short for all its choices, as a phone held sideways is (issue #72):
 * every choice can still be scrolled to and picked.
 */
@RunWith(AndroidJUnit4::class)
class LogSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val now = LocalDateTime.of(2026, 12, 18, 16, 5)

    @Test
    fun everyChoiceCanBeReachedWhenTheSheetIsShorterThanItsContent() {
        var picked: LogChoice? = null
        composeRule.setContent {
            // About the height a landscape phone leaves for the sheet.
            Box(Modifier.height(300.dp)) {
                val sheet = LogSheet(now, Logbook(emptyList()))
                NestBabyTheme { LogSheetContent(sheet, SheetActions { picked = it }) }
            }
        }
        for ((label, choice) in listOf("Vaccine" to LogChoice.VACCINE, "Memory" to LogChoice.MEMORY)) {
            composeRule
                .onNodeWithText(label)
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            assertEquals(choice, picked)
        }
    }
}
