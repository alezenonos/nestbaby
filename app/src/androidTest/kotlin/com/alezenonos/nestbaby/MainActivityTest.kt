package com.alezenonos.nestbaby

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Launches the real app on a device and logs a nappy through the + sheet. */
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
        composeRule.onNodeWithText("Nappy").performClick()
        composeRule.onNodeWithText("Dry").performClick()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithText("Nappy · dry").assertIsDisplayed()
    }
}
