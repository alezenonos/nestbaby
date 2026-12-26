package com.alezenonos.nestbaby.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.EntryStore
import com.alezenonos.nestbaby.logbook.FoodMark
import com.alezenonos.nestbaby.logbook.HealthProfile
import com.alezenonos.nestbaby.logbook.HealthRow
import com.alezenonos.nestbaby.logbook.HealthTable
import com.alezenonos.nestbaby.logbook.InMemoryEntryStore
import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.ui.family.AskingAboutReactions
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
import java.time.LocalDateTime

/** A parent who notes a reaction is asked about the allergies once; nothing is added unless they save the form. */
@RunWith(AndroidJUnit4::class)
class FoodReactionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private object Family : LogContext {
        override val authorId = "user-me"
        override val familyId = "family-1"
        override val childId = "child-1"

        override fun nameOf(userId: String) = "Someone"
    }

    private class Table : HealthTable {
        val stored = MutableStateFlow(emptyList<HealthRow>())

        override fun rows(
            familyId: String,
            childId: String,
        ) = stored

        override suspend fun insert(row: HealthRow) {
            stored.value += row
        }

        override suspend fun update(
            id: String,
            changes: Map<String, String?>,
        ) = Unit

        override suspend fun delete(id: String) = Unit
    }

    private val scope = CoroutineScope(Dispatchers.Main)
    private val table = Table()
    private val question = "Add Egg to the allergies?"
    private lateinit var store: EntryStore

    @After
    fun stop() = scope.cancel()

    @Test
    fun theFoodIsOnTheAllergiesOnceTheFormIsSaved() {
        show(HealthProfile(table, MutableStateFlow(Family), scope))
        logReactionTo("Egg")
        composeRule.onNodeWithText("Open the allergy form").performClick()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("Egg"), table.stored.value.map { it.name })
        composeRule.onNodeWithText(question).assertDoesNotExist()
        logReactionTo("Egg")
        composeRule.onNodeWithText(question).assertDoesNotExist()
    }

    @Test
    fun notNowAddsNothing() {
        show(HealthProfile(table, MutableStateFlow(Family), scope))
        logReactionTo("Egg")
        composeRule.onNodeWithText(question).assertIsDisplayed()
        composeRule.onNodeWithText("Not now").performClick()
        composeRule.onNodeWithText(question).assertDoesNotExist()
        assertEquals(emptyList<HealthRow>(), table.stored.value)
    }

    @Test
    fun aGuestIsNotAsked() {
        show(profile = null)
        logReactionTo("Egg")
        composeRule.onNodeWithText(question).assertDoesNotExist()
    }

    private fun show(profile: HealthProfile?) {
        val kept = InMemoryEntryStore(Logbook(emptyList()))
        composeRule.setContent { NestBabyTheme { AskingAboutReactions(kept, profile) { store = it } } }
        composeRule.waitForIdle()
    }

    private fun logReactionTo(food: String) {
        val noon = LocalDateTime.of(2026, 12, 18, 12, 0)
        val meal = Entry.Solids(noon, YOU, food, marks = listOf(FoodMark(food, reaction = "")))
        composeRule.runOnIdle { store.add(meal) }
        composeRule.waitForIdle()
    }
}
