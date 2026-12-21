package com.alezenonos.nestbaby.ui.reminders

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.reminders.ReminderSettings
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * After notifications are refused, Android stops showing its own prompt, so the screen offers a way to
 * the phone's notification settings for this app (issue #75).
 */
@RunWith(AndroidJUnit4::class)
class RemindersRefusedTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun aRefusalOffersTheNotificationSettings() {
        var opened = 0
        composeRule.setContent {
            NestBabyTheme {
                RemindersScreen(
                    ReminderSettings(),
                    Notes(NOTIFICATIONS_REFUSED, onOpenNotificationSettings = { opened++ }),
                    {},
                    {},
                ) { _, _ -> }
            }
        }
        composeRule.onNodeWithText("Open notification settings").assertIsDisplayed().performClick()
        assertEquals(1, opened)
    }

    @Test
    fun withoutARefusalThereIsNoSettingsButton() {
        composeRule.setContent {
            NestBabyTheme { RemindersScreen(ReminderSettings(), Notes(), {}, {}) { _, _ -> } }
        }
        assertTrue(composeRule.onAllNodesWithTextCount("Open notification settings") == 0)
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(text: String) =
        onAllNodes(
            androidx.compose.ui.test
                .hasText(text),
        ).fetchSemanticsNodes().size
}
