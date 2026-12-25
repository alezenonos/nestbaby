package com.alezenonos.nestbaby.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.InMemoryEntryStore
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Milk
import com.alezenonos.nestbaby.logbook.NappyKind
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.quicklog.LogKind
import com.alezenonos.nestbaby.quicklog.SheetKinds
import com.alezenonos.nestbaby.reminders.KeyValues
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/** The + sheet's quick buttons: one tap saves, a wrong tap can be undone, and a kind can be switched off. */
@RunWith(AndroidJUnit4::class)
class QuickButtonsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val now = LocalDateTime.of(2026, 12, 25, 16, 5)
    private val lastBottle =
        Entry.Bottle(now.minusHours(8), "Sam", 200, Milk.FORMULA, brand = "Kendamil", variation = "Goat")
    private val store = InMemoryEntryStore(Logbook(listOf(lastBottle)))
    private val kinds = SheetKinds(PhoneMap())

    private val added get() = store.book.value.entries - lastBottle

    @Test
    fun oneTapSavesABottleWithTheLastMilkAndUndoRemovesIt() {
        openSheet()
        composeRule.onNodeWithText("Bottle, Kendamil Goat").assertIsDisplayed()
        composeRule.onNodeWithText("120 ml").performClick()
        val saved = added.single() as Entry.Bottle
        assertEquals(listOf(now, YOU, 120, "Kendamil"), listOf(saved.at, saved.by, saved.millilitres, saved.brand))
        composeRule.onNodeWithText("Bottle, 120 ml saved").assertIsDisplayed()
        composeRule.onNodeWithText("Undo").performClick()
        composeRule.waitForIdle()
        assertEquals(emptyList<Entry>(), added)
    }

    @Test
    fun oneTapSavesANappyAndItsDetailsCanBeChanged() {
        openSheet()
        composeRule.onNodeWithText("Wet").performClick()
        assertEquals(NappyKind.WET, (added.single() as Entry.Nappy).kind)
        composeRule.onNodeWithText("Change time or details").performClick()
        composeRule.onNodeWithText("Edit nappy").assertIsDisplayed()
        composeRule.onNodeWithText("Dry").performClick()
        composeRule.onNodeWithText("Save").performClick()
        assertEquals(NappyKind.DRY, (added.single() as Entry.Nappy).kind)
    }

    @Test
    fun theSavedBarLeavesWhenAFormOpensSoItNeverCoversSave() {
        openSheet()
        composeRule.onNodeWithText("Wet").performClick()
        composeRule.onNodeWithText("Wet nappy saved").assertIsDisplayed()
        openSheet()
        composeRule.onNodeWithContentDescription("Open the bottle form").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Wet nappy saved").assertDoesNotExist()
        composeRule.onNodeWithText("Save").performClick()
        assertEquals(2, added.size)
    }

    @Test
    fun aSideStartsTheTimerAndTheSheetThenLeadsBackToIt() {
        openSheet()
        composeRule.onNodeWithText("Right").performClick()
        val feed = added.single() as Entry.Breastfeed
        assertTrue(feed.running)
        assertEquals(Side.RIGHT, feed.side)
        composeRule.onNodeWithText("Stop and save").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()
        openSheet()
        composeRule.onNodeWithText("Open the timer").performClick()
        composeRule.onNodeWithText("Stop and save").assertIsDisplayed()
        assertEquals(1, added.size)
    }

    @Test
    fun aKindSwitchedOffLeavesTheSheetUntilItIsSwitchedOn() {
        openSheet()
        composeRule.onNodeWithText("Solids").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Choose").performScrollTo().performClick()
        composeRule
            .onNodeWithText("Solids")
            .performScrollTo()
            .performClick()
            .assertIsOff()
        assertEquals(setOf(LogKind.SOLIDS), kinds.hidden.value)
        composeRule.onNodeWithContentDescription("Back").performScrollTo().performClick()
        composeRule.onNodeWithText("Everything else").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Solids").assertDoesNotExist()
    }

    @Test
    fun theLastKindLeftOnCannotBeSwitchedOff() {
        (LogKind.entries - LogKind.NAPPY).forEach { kinds.turn(it, on = false) }
        openSheet()
        composeRule.onNodeWithText("Everything else").assertDoesNotExist()
        composeRule.onNodeWithText("Choose").performClick()
        composeRule.onNodeWithText("Nappy").performScrollTo().assertIsNotEnabled()
    }

    private var shown = false

    private fun openSheet() {
        if (!shown) {
            val logging = Logging(store, phone = PhoneSettings(kinds = kinds))
            composeRule.setContent { NestBabyApp(clock = { now }, ticking = false, logging = logging) }
            shown = true
        }
        composeRule.onNodeWithContentDescription("Log something").performClick()
    }

    /** What the phone would keep, in a map. */
    private class PhoneMap : KeyValues {
        private val values = mutableMapOf<String, String>()

        override fun get(key: String): String? = values[key]

        override fun put(
            key: String,
            value: String?,
        ) {
            if (value == null) values.remove(key) else values[key] = value
        }

        override fun clear() = values.clear()
    }
}
