package com.alezenonos.nestbaby.ui

import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.logbook.SampleBaby
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/** On a phone with a tall status bar, as one with a camera cutout has, each tab's title stays clear below it. */
@RunWith(AndroidJUnit4::class)
class StatusBarTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun todaysTitleIsClearOfATallStatusBar() = assertTitleIsClear(Tab.TODAY, SampleBaby.NAME)

    @Test
    fun timelinesTitleIsClearOfATallStatusBar() = assertTitleIsClear(Tab.TIMELINE, "Timeline")

    @Test
    fun memoriesTitleIsClearOfATallStatusBar() = assertTitleIsClear(Tab.MEMORIES, "Memories")

    @Test
    fun familysTitleIsClearOfATallStatusBar() = assertTitleIsClear(Tab.FAMILY, "Family")

    private fun assertTitleIsClear(
        tab: Tab,
        title: String,
    ) {
        val bar = with(composeRule.density) { STATUS_BAR.roundToPx() }
        val insets =
            WindowInsetsCompat
                .Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, bar, 0, 0))
                .build()
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(insets)) {
                NestBabyTheme { NestBabyApp(clock = { now }, ticking = false, start = Start(tab)) }
            }
        }
        // The tab bar repeats the name lower down; the title comes first.
        val top =
            composeRule
                .onAllNodesWithText(title)
                .onFirst()
                .getUnclippedBoundsInRoot()
                .top
        assertTrue("\"$title\" starts at $top, under a $STATUS_BAR status bar", top >= STATUS_BAR + CLEAR_GAP)
    }

    private companion object {
        val now: LocalDateTime = LocalDateTime.of(2026, 12, 18, 16, 5)
        val STATUS_BAR = 60.dp
        val CLEAR_GAP = 8.dp
    }
}
