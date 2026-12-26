package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.logbook.DoseUnit
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/**
 * What goes with a typed value stays in reach while it is typed: here the forms get only the room a phone
 * leaves above its keyboard, and nothing is scrolled after the typing.
 */
@RunWith(AndroidJUnit4::class)
class TypingRoomTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val now = LocalDateTime.of(2026, 12, 25, 10, 0)
    private val book = Logbook(listOf(Entry.Medicine(now.minusDays(1), YOU, "Vitamin D", "2", DoseUnit.ML)))

    @Test
    fun aDosesUnitIsPickedRightAfterItsAmount() {
        val saved = mutableListOf<Entry.Medicine>()
        composeRule.setContent {
            NestBabyTheme { Box(Modifier.height(ROOM)) { MedicineScreen(null, Shown(now, book), {}) { saved += it } } }
        }
        composeRule.onNodeWithText("Vitamin D").performClick()
        composeRule.onNodeWithText("Amount").performClick()
        composeRule.onNodeWithText("Amount").performTextInput("5")
        composeRule.onNodeWithText("drops").performClick()
        composeRule.onNodeWithText("Save").performClick()
        assertEquals(listOf("5" to DoseUnit.DROPS), saved.map { it.amount to it.unit })
    }

    @Test
    fun aBrandIsPickedRightAfterTypingItsStart() {
        val saved = mutableListOf<Entry.Bottle>()
        composeRule.setContent {
            NestBabyTheme {
                Box(Modifier.height(ROOM)) { BottleScreen(null, now, Logbook(emptyList()), {}) { saved += it } }
            }
        }
        composeRule.onNodeWithText("Search or type a brand").performScrollTo().performClick()
        composeRule.onNodeWithText("Search or type a brand").performTextInput("Almi")
        composeRule.onNodeWithText("Almiron").performClick()
        composeRule.onNodeWithText("Save").performClick()
        assertEquals(listOf("Almiron"), saved.map { it.brand })
    }

    private companion object {
        /** From the status bar to the keyboard on a tall phone, measured on one with its number keyboard open. */
        val ROOM = 500.dp
    }
}
