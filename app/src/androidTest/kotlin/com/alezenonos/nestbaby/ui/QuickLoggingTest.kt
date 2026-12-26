package com.alezenonos.nestbaby.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.logbook.Colour
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Milk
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
    fun aMealTakesSeveralFoodsAndATappedOneCanBeTakenBack() {
        val book = Logbook(listOf(Entry.Solids(now.minusDays(1), "Sam", "Egg, Yogurt, Rizalevro")))
        show { SolidsScreen(null, Shown(now, book), {}) { solids = it } }
        tap("Egg")
        tap("Yogurt")
        tap("Rizalevro")
        tap("Egg")
        composeRule.onNodeWithText("Search or type a food").performTextInput("Pea mash")
        tap("Save")
        assertEquals("Yogurt, Rizalevro, Pea mash", solids?.food)
    }

    @Test
    fun aTypedFoodStaysWhenAnotherIsTapped() {
        val book = Logbook(listOf(Entry.Solids(now.minusDays(1), "Sam", "Egg")))
        show { SolidsScreen(null, Shown(now, book), {}) { solids = it } }
        composeRule.onNodeWithText("Search or type a food").performTextInput("Banana")
        tap("Egg")
        tap("Save")
        assertEquals("Egg, Banana", solids?.food)
    }

    @Test
    fun aBottleStartsAtTheLastAmountWithTheLastMilk() {
        val last = Entry.Bottle(now.minusHours(4), "Sam", 200, Milk.FORMULA, brand = "Kendamil", variation = "Goat")
        var bottle: Entry.Bottle? = null
        show { BottleScreen(null, now, Logbook(listOf(last)), {}) { bottle = it } }
        composeRule.onNodeWithText("Kendamil Goat").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Expressed milk").assertDoesNotExist()
        tap("Save")
        assertEquals(listOf(200, "Kendamil", "Goat"), listOf(bottle?.millilitres, bottle?.brand, bottle?.variation))
        tap("Change")
        tap("Expressed milk")
        tap("Save")
        assertEquals(listOf(200, Milk.EXPRESSED, ""), listOf(bottle?.millilitres, bottle?.milk, bottle?.brand))
    }

    @Test
    fun aMilkIsFoundByAMisspelledWholeNameAndANewOneCanBeAdded() {
        var bottle: Entry.Bottle? = null
        // With no bottle logged yet, the milk is asked first.
        show { BottleScreen(null, now, Logbook(emptyList()), {}) { bottle = it } }
        composeRule.onNodeWithText("Search or type a milk").performTextInput("kendalim organic")
        composeRule.onNodeWithText("Kendamil Organic").performClick()
        tap("Save")
        assertEquals(listOf("Kendamil", "Organic"), listOf(bottle?.brand, bottle?.variation))
        tap("Change")
        composeRule.onNodeWithText("Search or type a milk").performTextInput("Nuckies")
        composeRule.onNodeWithText("Add “Nuckies” as a new milk").performClick()
        tap("Save")
        assertEquals(listOf(Milk.FORMULA, "Nuckies", ""), listOf(bottle?.milk, bottle?.brand, bottle?.variation))
    }

    @Test
    fun aFoodThatIsNotInTheListIsAdded() {
        show { SolidsScreen(null, Shown(now, Logbook(emptyList())), {}) { solids = it } }
        composeRule.onNodeWithText("Search or type a food").performTextInput("Fig jam")
        tap("Add “Fig jam” as a new food")
        composeRule.onNodeWithText("Search or type a food").performTextInput("brocoli")
        tap("Broccoli")
        tap("Save")
        assertEquals("Fig jam, Broccoli", solids?.food)
    }

    @Test
    fun aFoodTypedNearAListedOneIsAskedAboutBeforeItIsSaved() {
        show { SolidsScreen(null, Shown(now, Logbook(emptyList())), {}) { solids = it } }
        composeRule.onNodeWithText("Search or type a food").performTextInput("brocoli, bananna")
        tap("Save")
        composeRule.onNodeWithText("Did you mean Broccoli?").assertIsDisplayed()
        assertNull(solids)
        composeRule.onNodeWithText("Yes, Broccoli").performClick()
        composeRule.onNodeWithText("No, keep “bananna”").performClick()
        assertEquals("Broccoli, bananna", solids?.food)
    }

    @Test
    fun aBottleAmountCanBeTypedOverTheLastOneAndTheButtonsStillWork() {
        val last = Entry.Bottle(now.minusHours(4), "Sam", 200, Milk.FORMULA)
        var bottle: Entry.Bottle? = null
        show { BottleScreen(null, now, Logbook(listOf(last)), {}) { bottle = it } }
        val amount = composeRule.onNodeWithContentDescription("Amount in millilitres")
        amount.performTextInput("300")
        tap("Save")
        assertEquals(300, bottle?.millilitres)
        tap("+")
        tap("Save")
        assertEquals(310, bottle?.millilitres)
        // Emptied again, the field shows and keeps the amount it had.
        amount.performTextInput("25")
        amount.performTextClearance()
        tap("Save")
        assertEquals(310, bottle?.millilitres)
        amount.performTextInput("450")
        composeRule.onNodeWithText("The largest bottle is 400 ml").assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertIsNotEnabled()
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
