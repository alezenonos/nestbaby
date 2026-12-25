package com.alezenonos.nestbaby.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.alezenonos.nestbaby.family.FamilyMember
import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.FoodMark
import com.alezenonos.nestbaby.logbook.HealthItem
import com.alezenonos.nestbaby.logbook.HealthKind
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Taste
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.ui.family.ReactionQuestion
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest
import java.time.LocalDate
import java.time.LocalDateTime

private val now = LocalDateTime.of(2026, 12, 20, 13, 5)
private val egg =
    HealthItem(HealthKind.ALLERGY, "Egg", "Hives around the mouth. Call Alex straight away.", shared = true, id = "1")
private val penicillin = HealthItem(HealthKind.ALLERGY, "Penicillin", shared = true, id = "2")
private val rash =
    HealthItem(
        kind = HealthKind.CONDITION,
        name = "Nappy rash",
        cream = "Barrier cream",
        creamWhen = "At every nappy change",
        shared = true,
        id = "3",
    )
private val reflux = HealthItem(HealthKind.CONDITION, "Reflux", shared = true, id = "4")
private val creams = Logbook(listOf(Entry.Cream(now.minusHours(2), "Family", "Barrier cream", id = "5")))

private fun tab(role: String): FamilyTab {
    val maria = FamilyMember("maria", "Maria", role, LocalDate.of(2026, 10, 18))
    val born = LocalDate.of(2026, 10, 16)
    val view = FamilyView("maria", "family", "child", "Mia", born, isOwner = false, members = listOf(maria))
    return FamilyTab(view, Invites({}, {}), {})
}

@Composable
private fun Today(
    items: List<HealthItem>,
    book: Logbook = creams,
    role: String = "guest",
) = NestBabyTheme {
    val shown = Shown(now, book, tab(role), health = items, syncedAt = now.withHour(11).withMinute(42))
    TodayScreen(shown, FeedCardActions({}, {}, {}), {})
}

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1100)
@Composable
fun GuestTodayWithCareScreenshot() = Today(listOf(egg, penicillin, rash, reflux))

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun GuestTodayNothingSharedScreenshot() = Today(emptyList(), Logbook(emptyList()))

/** Just logged, so the button waits. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun ParentTodayCreamJustAppliedScreenshot() =
    Today(listOf(egg, rash, reflux), Logbook(listOf(Entry.Cream(now, YOU, "Barrier cream", id = "6"))), "parent")

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 320, heightDp = 1300, fontScale = 2f)
@Composable
fun GuestTodayLargeTextScreenshot() = Today(listOf(egg, rash))

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun SolidsWithAllergiesScreenshot() =
    NestBabyTheme { SolidsScreen(null, Shown(now, creams, health = listOf(egg, penicillin)), {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun MedicineWithAllergiesScreenshot() =
    NestBabyTheme { MedicineScreen(null, Shown(now, creams, health = listOf(egg, penicillin)), {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun EditCreamScreenshot() =
    NestBabyTheme { CreamScreen(Entry.Cream(now, YOU, "Barrier cream"), Shown(now, creams), {}) {} }

private val marked =
    Entry.Solids(
        now,
        YOU,
        "Egg, Avocado",
        marks = listOf(FoodMark("Egg", Taste.OK, "Red cheeks after 20 minutes"), FoodMark("Avocado", Taste.LOVED)),
    )
private val avocado = Logbook(listOf(Entry.Solids(now.minusDays(2), YOU, "Avocado"), marked))

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1300)
@Composable
fun SolidsMarkedScreenshot() = NestBabyTheme { SolidsScreen(marked, Shown(now, avocado), {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 320, heightDp = 1900, fontScale = 2f)
@Composable
fun SolidsMarkedLargeTextScreenshot() = NestBabyTheme { SolidsScreen(marked, Shown(now, avocado), {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun MarkedMealScreenshot() = NestBabyTheme { EntryScreen(marked, {}, EntryChange({}, {})) }

/** After a parent notes a reaction. Only a question: nothing is on the allergies yet. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun ReactionQuestionScreenshot() = NestBabyTheme { ReactionQuestion("Egg", {}, {}) }
