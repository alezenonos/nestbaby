package com.alezenonos.nestbaby.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/**
 * At the largest system font size (200%) every short label stays on one line, whole: no word broken
 * mid-way and nothing cut off (issue #73).
 */
@RunWith(AndroidJUnit4::class)
class LargeFontTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val now = LocalDateTime.of(2026, 12, 18, 16, 5)

    @Test
    fun todayAndTheTabBarKeepEachLabelWholeAtTheLargestFont() {
        show { NestBabyApp(clock = { now }, ticking = false) }
        assertWhole("Today", "Timeline", "Memories", "Family", "Last feed", "Nappies", "Health")
    }

    @Test
    fun theLogSheetKeepsEachChoiceWholeAtTheLargestFont() {
        show { LogSheetContent(LogSheet(now, Logbook(emptyList())), SheetActions {}) }
        assertWhole(
            "Left",
            "Right",
            "60 ml",
            "120 ml",
            "Wet",
            "Dirty",
            "Both",
            "Other",
            "Solids",
            "Medicine",
            "Temperature",
            "Vaccine",
            "Growth",
            "Memory",
        )
    }

    private fun show(content: @Composable () -> Unit) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, LARGEST_FONT_SCALE)) {
                NestBabyTheme { content() }
            }
        }
    }

    private fun assertWhole(vararg labels: String) {
        for (label in labels) {
            val nodes = composeRule.onAllNodesWithText(label).fetchSemanticsNodes()
            assertTrue("no \"$label\" on screen", nodes.isNotEmpty())
            nodes.indices.forEach { i ->
                val layout = composeRule.onAllNodesWithText(label)[i].textLayout()
                assertTrue("\"$label\" breaks over ${layout.lineCount} lines", layout.lineCount == 1)
                assertTrue("\"$label\" is cut off", !layout.hasVisualOverflow)
            }
        }
    }

    private fun SemanticsNodeInteraction.textLayout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.first()
    }

    private companion object {
        // Android 14 and later offer up to 200% in Settings > Display > Font size.
        const val LARGEST_FONT_SCALE = 2f
    }
}
