package com.alezenonos.nestbaby.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.logbook.FestiveTips
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.memoryIdeas
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** The ideas under a new memory's empty title: a tap fills in the title, and typing one's own puts them away. */
@RunWith(AndroidJUnit4::class)
class MemoryIdeasScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 26)
    private val saved = mutableListOf<Memory>()

    @Test
    fun aNappySizeTakesThreeTapsAndIsSavedAsTheTitle() {
        openForm()
        tap("New nappy size")
        tap("5")
        composeRule.onNodeWithText("Nappy size 5").assertIsDisplayed()
        composeRule.onNodeWithText("Save").performClick()
        assertEquals(listOf("Nappy size 5" to today), saved.map { it.title to it.date })
    }

    @Test
    fun theSizeAfterTheSavedOneIsOneTap() {
        openForm(memories = listOf(Memory("Nappy size 4", today.minusDays(90), YOU)))
        tap("Nappy size 5")
        composeRule.onNodeWithText("Need an idea?").assertDoesNotExist()
        composeRule.onNodeWithText("Save").performClick()
        assertEquals("Nappy size 5", saved.single().title)
    }

    @Test
    fun moreIdeasShowsOthersAndComesBackToTheStart() {
        openForm()
        tap("More ideas")
        composeRule.onNodeWithText("New nappy size").assertDoesNotExist()
        tap("More ideas")
        tap("More ideas")
        composeRule.onNodeWithText("New nappy size").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theSizesGoBackToTheIdeas() {
        openForm()
        tap("New nappy size")
        tap("Other ideas")
        composeRule.onNodeWithText("New clothes size").assertIsDisplayed()
    }

    @Test
    fun typingATitlePutsTheIdeasAway() {
        openForm()
        composeRule.onNodeWithText("Title").performTextInput("The cat")
        composeRule.onNodeWithText("Need an idea?").assertDoesNotExist()
    }

    @Test
    fun anOldMemoryIsEditedWithoutIdeas() {
        openForm(initial = Memory("Came home", today.minusDays(3), YOU))
        composeRule.onNodeWithText("Need an idea?").assertDoesNotExist()
    }

    private fun tap(text: String) = composeRule.onNodeWithText(text).performScrollTo().performClick()

    private fun openForm(
        initial: Memory? = null,
        memories: List<Memory> = emptyList(),
    ) = composeRule.setContent {
        val help = MemoryHelp(today, FestiveTips(today.minusYears(1)), memoryIdeas("Mia", memories))
        MemoryFormScreen(initial, help, onBack = {}) { saved += it }
    }
}
