package com.alezenonos.nestbaby.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.InMemoryEntryStore
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.NappyKind
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/** The + on each of Today's cards: a short sheet with only that card's kinds, or the memory form. */
@RunWith(AndroidJUnit4::class)
class CardSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val now = LocalDateTime.of(2026, 12, 25, 16, 5)
    private val store = InMemoryEntryStore(Logbook(emptyList()))

    @Test
    fun theFeedCardOffersOnlyFeedsAndOneTapSaves() {
        tapAdd("Add a feed")
        composeRule.onNodeWithText("Which feed?").assertIsDisplayed()
        composeRule.onNodeWithText("Solids").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Wet").assertDoesNotExist()
        composeRule.onNodeWithText("Choose").assertDoesNotExist()
        composeRule.onNodeWithText("120 ml").performScrollTo().performClick()
        composeRule.onNodeWithText("Which feed?").assertDoesNotExist()
        val saved =
            store.book.value.entries
                .single() as Entry.Bottle
        assertEquals(120, saved.millilitres)
    }

    @Test
    fun theNappyCardOffersOnlyNappies() {
        tapAdd("Add a nappy")
        composeRule.onNodeWithText("Which nappy?").assertIsDisplayed()
        composeRule.onNodeWithText("60 ml").assertDoesNotExist()
        composeRule.onNodeWithText("Dirty").performClick()
        val saved =
            store.book.value.entries
                .single() as Entry.Nappy
        assertEquals(NappyKind.DIRTY, saved.kind)
    }

    @Test
    fun theHealthCardOpensTheFormOfWhatIsPicked() {
        tapAdd("Add to health")
        composeRule.onNodeWithText("Medicine").assertIsDisplayed()
        composeRule.onNodeWithText("Growth").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Temperature").performScrollTo().performClick()
        composeRule.onNodeWithText("Save").assertIsDisplayed()
        assertEquals(emptyList<Entry>(), store.book.value.entries)
    }

    @Test
    fun theMemoriesCardOpensTheMemoryForm() {
        tapAdd("Add a memory")
        composeRule.onNodeWithText("Save").assertIsDisplayed()
    }

    private fun tapAdd(label: String) {
        composeRule.setContent { NestBabyApp(clock = { now }, ticking = false, logging = Logging(store)) }
        composeRule.onNodeWithContentDescription(label).performScrollTo().performClick()
    }
}
