package com.alezenonos.nestbaby

import android.content.res.Configuration
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.look.ScreenSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Picks a dark screen on a device whose own look is light: the screens and what the phone shows while the app
 * starts turn dark, and go back to the phone's own when the parent picks that.
 */
@RunWith(AndroidJUnit4::class)
class DarkScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun backToThePhones() = (composeRule.activity.application as NestBabyApplication).screen.save(ScreenSettings())

    private val startsDark: Boolean
        get() {
            val mode = composeRule.activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            return mode == Configuration.UI_MODE_NIGHT_YES
        }

    /** How bright the left edge is, where the Screen screen shows only its background. */
    private fun edge(): Float {
        composeRule.waitForIdle()
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        return pixels[2, pixels.height / 2].luminance()
    }

    // The Family tab underneath says the same words.
    private fun choice(label: String) = composeRule.onNode(hasText(label) and isSelectable())

    @Test
    fun aDarkScreenIsPickedAndTakenBack() {
        val before = startsDark
        composeRule.onNodeWithText("Family").performClick()
        composeRule.onNodeWithText("Screen").performScrollTo().performClick()
        choice("Always dark").performClick()
        composeRule.waitUntil(WAIT) { startsDark }
        assertEquals(0f, edge(), DIM)

        // Still there after the activity starts over.
        composeRule.activityRule.scenario.recreate()
        choice("Always dark").assertIsSelected()
        assertEquals(0f, edge(), DIM)

        choice("Always light").performClick()
        composeRule.waitUntil(WAIT) { !startsDark }
        assertEquals(1f, edge(), DIM)

        choice("Same as the phone").performClick()
        composeRule.waitUntil(WAIT) { startsDark == before }
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Same as the phone").assertIsDisplayed()
    }

    private companion object {
        const val WAIT = 5_000L

        /** Paper is 0.93 bright and the dark look's 0.006. */
        const val DIM = 0.1f
    }
}
