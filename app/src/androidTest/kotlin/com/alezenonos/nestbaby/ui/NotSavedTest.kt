package com.alezenonos.nestbaby.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.logbook.FamilyWrites
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.PhoneSaves
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Issue 136: the parent hears of a change the phone could not save, and can save it after all. */
@RunWith(AndroidJUnit4::class)
class NotSavedTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val saves = PhoneSaves()
    private val scope = CoroutineScope(Dispatchers.Main + saves)
    private val saved = mutableListOf<String>()

    @After
    fun stop() = scope.cancel()

    @Test
    fun aChangeThatFailsIsAskedAboutUntilItIsSaved() {
        var full = true
        val writes = FamilyWrites(MutableStateFlow(Family), scope)
        composeRule.setContent { NestBabyTheme { NotSavedHost(saves, SnackbarHostState()) } }
        composeRule.onNodeWithText("Not saved yet").assertDoesNotExist()
        writes.write("dose") {
            check(!full) { "disk full" }
            saved += "dose"
        }
        composeRule.waitUntil { saves.unsaved.value.told == 1 }
        composeRule.onNodeWithText("Try again").performClick()
        // Still full: asked again.
        composeRule.waitUntil { saves.unsaved.value.told == 2 }
        full = false
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitUntil { saves.unsaved.value.count == 0 }
        composeRule.onNodeWithText("Not saved yet").assertDoesNotExist()
        assertEquals(listOf("dose"), saved)
    }

    private object Family : LogContext {
        override val familyId = "family-1"
        override val childId = "child-1"
        override val authorId = "user-me"

        override fun nameOf(userId: String) = "Someone"
    }
}
