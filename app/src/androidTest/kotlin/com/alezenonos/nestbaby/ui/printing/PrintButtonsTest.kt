package com.alezenonos.nestbaby.ui.printing

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.Milk
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.sampleLogbook
import com.alezenonos.nestbaby.ui.EntryChange
import com.alezenonos.nestbaby.ui.Header
import com.alezenonos.nestbaby.ui.MemoryActions
import com.alezenonos.nestbaby.ui.MemoryAround
import com.alezenonos.nestbaby.ui.MemoryScreen
import com.alezenonos.nestbaby.ui.Shown
import com.alezenonos.nestbaby.ui.Tab
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/** Design: Print is in a memory's menu and on the Memories tab, and prints the memories that are ticked. */
@RunWith(AndroidJUnit4::class)
class PrintButtonsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val now = LocalDateTime.of(2026, 12, 25, 9, 0)
    private val today = now.toLocalDate()
    private val smile = Memory("First smile", today.minusDays(9), YOU, id = "smile")
    private val memories = listOf(smile, smile.copy(title = "Steps", id = "steps"))
    private val shown = Shown(now, sampleLogbook(now), memories = memories)
    private var printed = 0

    @Test
    fun aMemorysMenuPrintsIt() {
        val actions = MemoryActions({}, EntryChange({}, {}), onPrint = { printed++ })
        composeRule.setContent { MemoryScreen(smile, MemoryAround(today.minusYears(1)), actions) }
        composeRule.onNodeWithContentDescription("More").performClick()
        composeRule.onNodeWithText("Print").performClick()

        composeRule.runOnIdle { assertEquals(1, printed) }
    }

    @Test
    fun aPhoneThatCannotPrintHasNoPrintInTheMenu() {
        composeRule.setContent {
            MemoryScreen(smile, MemoryAround(today.minusYears(1)), MemoryActions({}, EntryChange({}, {})))
        }
        composeRule.onNodeWithContentDescription("More").performClick()

        composeRule.onNodeWithText("Delete").assertExists()
        composeRule.onNodeWithText("Print").assertDoesNotExist()
    }

    @Test
    fun theMemoriesTabHasPrint() {
        composeRule.setContent { Header(Tab.MEMORIES, shown, onPrint = { printed++ }) {} }
        composeRule.onNodeWithContentDescription("Print memories").performClick()

        composeRule.runOnIdle { assertEquals(1, printed) }
    }

    @Test
    fun tickingAMemoryCountsItOnTheButton() {
        composeRule.setContent { PrintHost(shown) {} }
        composeRule.onNodeWithText("Print").assertIsNotEnabled()
        composeRule.onNodeWithText("Steps").performClick()
        composeRule.onNodeWithText("Print 1 memory").assertIsEnabled()
        composeRule.onAllNodesWithText("All 2").onFirst().performClick()
        composeRule.onNodeWithText("Print 2 memories").assertIsEnabled()
        composeRule.onNodeWithText("Mia's first year").assertDoesNotExist()
    }

    @Test
    fun afterTheFirstBirthdayThePageOfTheYearOpens() {
        val birthday = shown.born.plusYears(1).atTime(9, 0)
        val book = Logbook(listOf(Entry.Bottle(birthday.minusDays(1), YOU, 120, Milk.FORMULA)))
        composeRule.setContent { PrintHost(shown.copy(now = birthday, book = book)) {} }
        composeRule.waitUntil(WAIT) {
            composeRule.onAllNodesWithText("Mia's first year").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Mia's first year").performClick()

        composeRule.onNodeWithContentDescription(PAGE).assertExists()
        composeRule.onNodeWithText("Print").assertIsEnabled()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Print memories").assertExists()
    }

    private companion object {
        const val WAIT = 5_000L

        // One bottle of 120 ml.
        const val PAGE = "The page as it prints: 1 feed, Under 1 litre of milk from bottles"
    }
}
