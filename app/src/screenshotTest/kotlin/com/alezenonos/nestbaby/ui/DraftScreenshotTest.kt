package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.alezenonos.nestbaby.feeding.milksUsed
import com.alezenonos.nestbaby.logbook.BornEarly
import com.alezenonos.nestbaby.logbook.Category
import com.alezenonos.nestbaby.logbook.Colour
import com.alezenonos.nestbaby.logbook.DoseUnit
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.FestiveTips
import com.alezenonos.nestbaby.logbook.InMemoryEntryStore
import com.alezenonos.nestbaby.logbook.InMemoryMemoryStore
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.MemoryStore
import com.alezenonos.nestbaby.logbook.Milk
import com.alezenonos.nestbaby.logbook.NappyKind
import com.alezenonos.nestbaby.logbook.Portion
import com.alezenonos.nestbaby.logbook.SampleBaby
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.logbook.Sex
import com.alezenonos.nestbaby.logbook.Texture
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.changed
import com.alezenonos.nestbaby.logbook.doseQuestion
import com.alezenonos.nestbaby.logbook.memoryIdeas
import com.alezenonos.nestbaby.logbook.sampleLogbook
import com.alezenonos.nestbaby.quicklog.LogKind
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.alezenonos.nestbaby.sync.DailyLimit
import com.alezenonos.nestbaby.sync.SyncLabel
import com.alezenonos.nestbaby.sync.SyncNews
import com.alezenonos.nestbaby.sync.heldChanges
import com.android.tools.screenshot.PreviewTest
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

private val now = LocalDateTime.of(2026, 12, 18, 16, 5)

/**
 * The draft on [tab], over the sample entries and any [timed] breastfeeds still running; with [sync], as a
 * phone that syncs would show it; with [memories], over a family's own memories instead of the samples.
 */
@Composable
private fun App(
    tab: Tab,
    vararg timed: Entry.Breastfeed,
    sync: SyncNews? = null,
    memories: MemoryStore? = null,
) {
    val book = timed.fold(sampleLogbook(now)) { book, feed -> book.add(feed) }
    val logging = Logging(InMemoryEntryStore(book), sync = sync?.let { MutableStateFlow(it) }, memories = memories)
    NestBabyTheme { NestBabyApp(clock = { now }, ticking = false, start = Start(tab), logging = logging) }
}

private val usedParacetamol = Logbook(listOf(Entry.Medicine(now, YOU, "Paracetamol", "2.5", DoseUnit.ML)))
private val usedMedicines = usedParacetamol.add(Entry.Medicine(now.minusHours(1), YOU, "Ibuprofen", "2", DoseUnit.ML))

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun TodayScreenshot() = App(Tab.TODAY, Entry.Breastfeed(now.minusSeconds(754), YOU, Side.LEFT, null))

/** Issue #47: a phone that syncs says how; the longest label must fit beside the baby's name. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun TodayOfflineScreenshot() = App(Tab.TODAY, sync = SyncNews(SyncLabel.OFFLINE))

/** Daily entry limit design: changes over the limit wait on the phone, and Today says so. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun TodayWaitingScreenshot() =
    App(Tab.TODAY, sync = SyncNews(SyncLabel.WAITING, heldChanges(DailyLimit.LOGGED, waiting = 3)))

/** Design: a feed open an hour or more asks "Still feeding?"; two open feeds both show. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun TodayStillFeedingScreenshot() =
    App(
        Tab.TODAY,
        Entry.Breastfeed(now.minusMinutes(72), "Sam", Side.RIGHT, null),
        Entry.Breastfeed(now.minusMinutes(3), YOU, Side.LEFT, null),
    )

/** Design, Today cards: what the feeds card says after [last], with nothing else logged. */
@Composable
private fun TodayAfter(
    vararg last: Entry,
    actions: TodayActions = TodayActions(),
) = NestBabyTheme { TodayScreen(Shown(now, Logbook(last.toList())), FeedCardActions({}, {}, {}), {}, actions) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 600)
@Composable
fun TodayAfterBothSidesScreenshot() =
    TodayAfter(
        Entry.Breastfeed(now.minusMinutes(40), YOU, Side.LEFT, 12, ended = now.minusMinutes(28)),
        Entry.Breastfeed(now.minusMinutes(28), YOU, Side.RIGHT, 13, ended = now.minusMinutes(15)),
    )

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 600)
@Composable
fun TodayAfterMealScreenshot() {
    val foods = "Egg, avocado, oat porridge with pear, yogurt and a piece of toast"
    TodayAfter(Entry.Solids(now.minusMinutes(1439), YOU, foods, size = Portion.HALF))
}

/** A narrow phone with larger letters: what does not fit beside the time goes under it, never small. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 360, heightDp = 600, fontScale = 1.3f)
@Composable
fun TodayNarrowLargerLettersScreenshot() =
    TodayAfter(Entry.Solids(now.minusMinutes(1439), YOU, "Egg, avocado", size = Portion.HALF))

/** The day before beside today, on a narrow phone with larger letters. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 360, heightDp = 700, fontScale = 1.3f)
@Composable
fun TodayBesideYesterdayScreenshot() {
    val before = now.minusDays(1)
    TodayAfter(
        Entry.Bottle(now.minusHours(2), YOU, 200, Milk.FORMULA),
        Entry.Bottle(before.minusHours(1), YOU, 330, Milk.FORMULA),
        Entry.Bottle(before.minusHours(5), "Sam", 200, Milk.FORMULA),
        Entry.Nappy(before.minusHours(2), YOU, NappyKind.BOTH, rash = false),
    )
}

/** Design, Today cards: a meal nobody measured says only the food; a card with every kind switched off has no +. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 600)
@Composable
fun TodayAfterUnmeasuredMealScreenshot() =
    TodayAfter(
        Entry.Solids(now.minusDays(3), YOU, "Banana"),
        actions = TodayActions(hidden = setOf(LogKind.NAPPY, LogKind.MEMORY)),
    )

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun TimelineScreenshot() = App(Tab.TIMELINE)

// A family with nothing logged yet: the Timeline says so (issue #74).
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun TimelineEmptyScreenshot() = NestBabyTheme { TimelineScreen(Logbook(emptyList()), now.toLocalDate()) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun MemoriesScreenshot() = App(Tab.MEMORIES)

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun FamilyScreenshot() = App(Tab.FAMILY)

private val newFamily = Logbook(emptyList())

/** The + sheet over [book], for a parent who can choose what it offers. */
@Composable
private fun LogSheetOver(
    book: Logbook,
    guest: Boolean = false,
    hidden: Set<LogKind> = emptySet(),
) = NestBabyTheme { LogSheetContent(LogSheet(now, book, guest, hidden), SheetActions(onTurn = { _, _ -> }) {}) }

/** A family with an older baby: bottles, nappies and solids most, each last logged on another day. */
private val solidsBook =
    Logbook(
        List(9) {
            val milk = Entry.Bottle(now.minusDays(5L + it), "Sam", listOf(120, 200, 280)[it % 3], Milk.FORMULA)
            milk.copy(brand = "Kendamil", variation = "Goat")
        } +
            List(5) { Entry.Nappy(now.minusDays(5L + it), YOU, NappyKind.WET, rash = false) } +
            List(4) { Entry.Solids(now.minusDays(5L + it), YOU, "Egg, Yogurt, Rizalevro") } +
            Entry.Solids(now.minusHours(25), "Sam", "Egg, Yogurt") +
            Entry.Nappy(now.minusHours(26), "Sam", NappyKind.WET, rash = false) +
            Entry.Bottle(now.minusHours(4), "Sam", 200, Milk.FORMULA, brand = "Kendamil", variation = "Goat"),
    )

/** Design: the three kinds logged most, with the family's own amounts and what was last logged. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun LogSheetQuickButtonsScreenshot() = LogSheetOver(solidsBook)

/** Design, Today cards: the + on the feeds card offers only feeds. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 600)
@Composable
fun FeedCardSheetScreenshot() = CardSheetOver(Category.FEED)

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 600)
@Composable
fun HealthCardSheetScreenshot() = CardSheetOver(Category.HEALTH)

@Composable
private fun CardSheetOver(card: Category) =
    NestBabyTheme { CardSheetContent(card, LogSheet(now, solidsBook), SheetActions {}) }

/** Design: while a feed runs its card leads to the timer. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun LogSheetFeedingScreenshot() =
    LogSheetOver(Logbook(listOf(Entry.Breastfeed(now.minusMinutes(5), YOU, Side.LEFT, null))))

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1000)
@Composable
fun ChooseKindsScreenshot() =
    NestBabyTheme {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ChooseKinds(LogSheet(now, newFamily, hidden = LogKind.entries.toSet() - LogKind.NAPPY), {}) { _, _ -> }
        }
    }

/** Design: after a one-tap save the bar offers Undo and the entry's form. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 160)
@Composable
fun SavedBarScreenshot() = NestBabyTheme { Column { SavedBar("Bottle, 200 ml saved", {}) {} } }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun LogSheetScreenshot() = LogSheetOver(newFamily)

// A phone held sideways: the choices below the first row are reached by scrolling (issue #72).
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 844, heightDp = 390)
@Composable
fun LogSheetLandscapeScreenshot() = LogSheetOver(newFamily)

// The phone's largest font size (200%): labels shrink to stay on one line, whole (issue #73).
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844, fontScale = 2f)
@Composable
fun LogSheetLargestFontScreenshot() = LogSheetOver(newFamily)

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844, fontScale = 2f)
@Composable
fun TodayLargestFontScreenshot() = App(Tab.TODAY)

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun BottleScreenshot() = NestBabyTheme { BottleScreen(null, now, Logbook(emptyList()), {}) {} }

private val formulaBook =
    Logbook(
        listOf(
            Entry.Bottle(now.minusHours(3), "Sam", 150, Milk.FORMULA, brand = "Kendamil", variation = "Goat"),
            Entry.Bottle(now.minusDays(2), "You", 120, Milk.FORMULA, brand = "Nactalia", variation = "Gold"),
        ),
    )

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun BottleLastFormulaScreenshot() = NestBabyTheme { BottleScreen(null, now, formulaBook, {}) {} }

@Composable
private fun MilksFor(typed: String) = NestBabyTheme { MilkSearch(typed, formulaBook.milksUsed(), {}, {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun MilkPickerScreenshot() = MilksFor("")

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 420)
@Composable
fun MilkPickerMisspelledScreenshot() = MilksFor("kendalim organic")

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 420, fontScale = 2f)
@Composable
fun MilkPickerNewMilkLargestFontScreenshot() = MilksFor("Nuckies")

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun BottleUsualAmountsScreenshot() = NestBabyTheme { BottleScreen(null, now, solidsBook, {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844, fontScale = 2f)
@Composable
fun BottleLargestFontScreenshot() = NestBabyTheme { BottleScreen(null, now, solidsBook, {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun BottleWithoutAmountScreenshot() {
    val bottle = Entry.Bottle(now.minusHours(3), "Sam", 0, Milk.FORMULA)
    NestBabyTheme { BottleScreen(bottle, now, solidsBook, {}) {} }
}

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun NappyScreenshot() = NestBabyTheme { NappyScreen(null, now, {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun NappyDirtyScreenshot() =
    NestBabyTheme {
        val nappy = Entry.Nappy(now, YOU, NappyKind.DIRTY, rash = false, texture = Texture.MUSHY, colour = Colour.YELLOW)
        NappyScreen(nappy, now, {}) {}
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun FeedTimerScreenshot() =
    NestBabyTheme {
        val side = Entry.Breastfeed(now.minusSeconds(754), YOU, Side.LEFT, null)
        FeedTimerScreen(OpenFeed(side, side.at, Duration.ofSeconds(754)), {}, {}, {})
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun EmptyTodayScreenshot() =
    NestBabyTheme { TodayScreen(Shown(now, Logbook(emptyList())), FeedCardActions({}, {}, {}), {}) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun MedicineScreenshot() = NestBabyTheme { MedicineScreen(null, Shown(now, usedMedicines), {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun MedicineFilledScreenshot() =
    NestBabyTheme {
        MedicineScreen(Entry.Medicine(now, "Sam", "Paracetamol", "2.5", DoseUnit.ML), Shown(now, usedParacetamol), {}) {}
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun MedicineWithoutDoseScreenshot() =
    NestBabyTheme {
        MedicineScreen(Entry.Medicine(now, "Another app", "Vitamin D", "", DoseUnit.ML), Shown(now, Logbook(emptyList())), {}) {}
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun TemperatureScreenshot() = NestBabyTheme { TemperatureScreen(null, now, {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun VaccineScreenshot() = NestBabyTheme { VaccineScreen(null, Shown(now, Logbook(emptyList())), {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun BreastfeedScreenshot() = NestBabyTheme { BreastfeedScreen(null, now, Logbook(emptyList()), {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun SolidsScreenshot() = NestBabyTheme { SolidsScreen(null, Shown(now, Logbook(emptyList())), {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun SolidsYourFoodsScreenshot() =
    NestBabyTheme {
        val book = Logbook(listOf(Entry.Solids(now.minusHours(2), "Sam", "Koupepia", 30)))
        SolidsScreen(null, Shown(now, book), {}) {}
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 120)
@Composable
fun SolidsNotWeighedScreenshot() = NestBabyTheme { Column(Modifier.padding(20.dp)) { Weight(null) {} } }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun SolidsEditScreenshot() =
    NestBabyTheme {
        val solids = Entry.Solids(now, YOU, "Egg, Koupepia", grams = 35, size = Portion.HALF)
        SolidsScreen(solids, Shown(now, solidsBook), {}) {}
    }

private val changedDose = Entry.Medicine(now.minusMinutes(90), "Sam", "Paracetamol", "2.5", DoseUnit.ML).changed(by = "You")

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun EntryScreenshot() = NestBabyTheme { EntryScreen(changedDose, {}, EntryChange({}, {})) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun EntryGuestCannotChangeScreenshot() = NestBabyTheme { EntryScreen(changedDose, {}, change = null) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun LogSheetGuestScreenshot() = LogSheetOver(newFamily, guest = true)

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun DeleteDialogScreenshot() = NestBabyTheme { EntryScreen(changedDose, {}, EntryChange({}, {}), startAsking = true) }

private val ideas = memoryIdeas(SampleBaby.NAME, listOf(Memory("Nappy size 1", now.toLocalDate().minusDays(30), YOU)))

/** What the form goes by on a phone set to Cyprus. */
private val help = MemoryHelp(now.toLocalDate(), FestiveTips(SampleBaby.born, "CY"), ideas)

private val changedMemory =
    Memory(
        "First smile",
        now.toLocalDate().minusDays(2),
        "Sam",
        "Smiled at Sam during bath time, then again at Grandma on the video call.",
        changedBy = YOU,
    )

/** Design: a new memory starts on today, with Save off until it has a title and a few ideas for one. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun MemoryFormScreenshot() = NestBabyTheme { MemoryFormScreen(null, help, {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844, fontScale = 2f)
@Composable
fun MemoryFormLargestFontScreenshot() = NestBabyTheme { MemoryFormScreen(null, help, {}) {} }

/** Design: a new nappy size asks which one, once; after that the idea is the next size. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390)
@Composable
fun NappySizeIdeaScreenshot() = NestBabyTheme { MemoryIdeas(ideas, startAsking = true) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun MemoryEditScreenshot() = NestBabyTheme { MemoryFormScreen(changedMemory, help, {}) {} }

/** Design: a memory's own page says who wrote it and who last changed it. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun MemoryScreenshot() = NestBabyTheme { MemoryScreen(changedMemory, MemoryAround(SampleBaby.born), MemoryActions({}, EntryChange({}, {}))) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun DeleteMemoryDialogScreenshot() = NestBabyTheme { MemoryScreen(changedMemory, MemoryAround(SampleBaby.born), MemoryActions({}, EntryChange({}, {})), startAsking = true) }

/** Issue #48: a signed-in family with no memories yet sees none, not the draft's sample memories. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun MemoriesOfAFamilyWithNoneScreenshot() = App(Tab.MEMORIES, memories = InMemoryMemoryStore(emptyList()))

/** Issue #48: Today's Memories card counts the family's own memories: none yet. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun TodayOfAFamilyWithNoMemoriesScreenshot() = App(Tab.TODAY, memories = InMemoryMemoryStore(emptyList()))

private val born = SampleBaby.born

/** The sample baby's measurements from birth to nine weeks. */
private val growthBook =
    Logbook(
        listOf(
            Entry.Growth(born.atTime(9, 0), YOU, grams = 3350, lengthMm = 500, headMm = 345),
            Entry.Growth(born.plusDays(10).atTime(11, 0), "Sam", grams = 3420),
            Entry.Growth(born.plusDays(33).atTime(10, 0), YOU, grams = 4300, lengthMm = 545, headMm = 370),
            Entry.Growth(now.minusHours(5), "Sam", grams = 5240, lengthMm = 580, headMm = 385),
        ),
    )

/** Growth design: any one measure is enough, so Save is off only while all are empty. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun GrowthFormScreenshot() = NestBabyTheme { GrowthFormScreen(null, now, born, {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun GrowthEditScreenshot() =
    NestBabyTheme { GrowthFormScreen(Entry.Growth(now, YOU, grams = 5240, headMm = 385), now, born, {}) {} }

/** Issue 106: on a US phone too the calendar goes by the app's English, with weeks from Monday. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844, locale = "en-rUS")
@Composable
fun DateDialogOnUsPhoneScreenshot() {
    // A month gone by, so that no day in it is ever marked as today.
    val day = LocalDate.of(2025, 12, 3)
    NestBabyTheme { DateDialog(day, LocalDate.MIN..day, onDismiss = {}) {} }
}

/** Issue 136: a change this phone could not save. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun NotSavedDialogScreenshot() = NestBabyTheme { NotSavedDialog(1, {}) {} }

/** Issue 151: going back from a form that was filled in asks first. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun DiscardDialogScreenshot() = NestBabyTheme { ConfirmDiscard({}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun GrowthScreenshot() = NestBabyTheme { GrowthScreen(growthBook, born, GrowthActions({}, {}, {})) }

/** Growth design: the published curves behind the line, with their source and how to read them. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun GrowthCurvesScreenshot() =
    NestBabyTheme { GrowthScreen(growthBook, born, GrowthActions({}, {}, {}), Curves(Sex.GIRL) {}) }

/** Growth design: a guest sees the curves a parent picked, and cannot change them. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun GrowthCurvesGuestScreenshot() =
    NestBabyTheme { GrowthScreen(growthBook, born, GrowthActions({}, {}, {}), Curves(Sex.BOY)) }

/** Health profile design: for a baby born early the curves count from the due date, and say so. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1100)
@Composable
fun GrowthCurvesBornEarlyScreenshot() =
    NestBabyTheme {
        val curves = Curves(Sex.GIRL, BornEarly(born, born.plusDays(25))) {}
        GrowthScreen(growthBook, born, GrowthActions({}, {}, {}), curves)
    }

/** Growth design: one measurement is a single named point, not an empty chart. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun GrowthOnePointScreenshot() =
    NestBabyTheme {
        val book = Logbook(listOf(Entry.Growth(now, YOU, grams = 5200)))
        GrowthScreen(book, born, GrowthActions({}, {}, {}))
    }

/** Growth design: Today leads to the Growth screen once something was measured. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun TodayGrowthScreenshot() = NestBabyTheme { TodayScreen(Shown(now, growthBook), FeedCardActions({}, {}, {}), {}) }

private val night = LocalDateTime.of(2026, 12, 19, 0, 20)

/** Issue 101: after midnight the last feed is still last night's, and rows from another day name it. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun TodayAfterMidnightScreenshot() =
    NestBabyTheme {
        val book =
            Logbook(
                listOf(
                    Entry.Nappy(night.minusMinutes(8), YOU, NappyKind.WET, rash = false),
                    Entry.Bottle(night.minusMinutes(42), "Sam", 120, Milk.FORMULA),
                    Entry.Medicine(night.minusDays(2), YOU, "Vitamin D", "2", DoseUnit.DROPS),
                ),
            )
        TodayScreen(Shown(night, book), FeedCardActions({}, {}, {}), {})
    }

/** Issue 106: a long memory title takes two lines of its card, not the whole screen. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun TodayLongMemoryScreenshot() {
    val title = "The first time we all went to the sea together and she laughed at every single wave until bedtime"
    App(Tab.TODAY, memories = InMemoryMemoryStore(listOf(Memory(title, now.toLocalDate(), "Sam", ""))))
}

/** Issue 104: a dose far above the usual asks before it is saved. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun MedicineUnusualDoseScreenshot() =
    NestBabyTheme { ConfirmDose(checkNotNull(doseQuestion("250", DoseUnit.ML)), {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 300)
@Composable
fun DidYouMeanScreenshot() = NestBabyTheme { DidYouMean("brocoli", "Broccoli", {}, {}) {} }

/** Issue 105: a measurement from before the birth says why it cannot be saved. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun GrowthBeforeBirthScreenshot() =
    NestBabyTheme {
        GrowthFormScreen(Entry.Growth(born.minusDays(3).atTime(9, 0), YOU, grams = 3350), now, born, {}) {}
    }
