package com.alezenonos.nestbaby.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.logbook.Colour
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.NappyKind
import com.alezenonos.nestbaby.logbook.Portion
import com.alezenonos.nestbaby.logbook.Texture
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/** The solids and nappy forms: the extras can be skipped, picked, and taken back. */
@RunWith(AndroidJUnit4::class)
class QuickLoggingTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val now = LocalDateTime.of(2026, 12, 21, 12, 0)
    private var solids: Entry.Solids? = null
    private var nappy: Entry.Nappy? = null

    @Test
    fun solidsSaveWithOnlyAFood() {
        show { SolidsScreen(null, Shown(now, Logbook(emptyList())), {}) { solids = it } }
        composeRule.onNodeWithText("Search or type a food").performTextInput("Banana")
        tap("Save")
        assertEquals("Banana", solids?.food)
        assertNull(solids?.size)
        assertNull(solids?.grams)
    }

    @Test
    fun aRoughSizeCanBeTakenBackAndGramsWaitUnderMoreDetail() {
        show { SolidsScreen(null, Shown(now, Logbook(emptyList())), {}) { solids = it } }
        composeRule.onNodeWithText("Search or type a food").performTextInput("Banana")
        tap("A little")
        composeRule.onNodeWithText("Not weighed").assertDoesNotExist()
        tap("More detail")
        composeRule.onNodeWithText("Not weighed").assertIsDisplayed()
        tap("+")
        tap("Save")
        assertEquals(Portion.LITTLE, solids?.size)
        assertEquals(20, solids?.grams)
        tap("A little")
        tap("Save")
        assertNull(solids?.size)
    }

    @Test
    fun onlyADirtyNappyAsksForTextureAndColourAndBothCanBeSkipped() {
        show { NappyScreen(null, now, {}) { nappy = it } }
        tap("Wet")
        composeRule.onNodeWithText("Mushy").assertDoesNotExist()
        tap("Dirty")
        tap("Save")
        assertEquals(NappyKind.DIRTY, nappy?.kind)
        assertNull(nappy?.texture)
        assertNull(nappy?.colour)
        tap("Mushy")
        tap("Grey")
        tap("Save")
        assertEquals(Texture.MUSHY, nappy?.texture)
        assertEquals(Colour.GREY, nappy?.colour)
        tap("Wet")
        tap("Save")
        assertNull(nappy?.texture)
        assertNull(nappy?.colour)
    }

    private fun show(form: @Composable () -> Unit) = composeRule.setContent { NestBabyTheme { form() } }

    private fun tap(label: String) {
        val node = composeRule.onNodeWithText(label)
        if (label != "Save") node.performScrollTo()
        node.performClick()
    }
}
