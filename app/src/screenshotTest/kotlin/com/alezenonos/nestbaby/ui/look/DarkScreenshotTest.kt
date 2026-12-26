package com.alezenonos.nestbaby.ui.look

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.Preview
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Festive
import com.alezenonos.nestbaby.logbook.InMemoryEntryStore
import com.alezenonos.nestbaby.logbook.InMemoryMemoryStore
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.Sex
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.sampleLogbook
import com.alezenonos.nestbaby.look.ScreenChoice
import com.alezenonos.nestbaby.look.ScreenSettings
import com.alezenonos.nestbaby.ui.Curves
import com.alezenonos.nestbaby.ui.FullScreen
import com.alezenonos.nestbaby.ui.GrowthActions
import com.alezenonos.nestbaby.ui.GrowthScreen
import com.alezenonos.nestbaby.ui.LogSheet
import com.alezenonos.nestbaby.ui.LogSheetContent
import com.alezenonos.nestbaby.ui.Logging
import com.alezenonos.nestbaby.ui.NestBabyApp
import com.alezenonos.nestbaby.ui.SavedBar
import com.alezenonos.nestbaby.ui.SheetActions
import com.alezenonos.nestbaby.ui.Shown
import com.alezenonos.nestbaby.ui.SolidsScreen
import com.alezenonos.nestbaby.ui.Start
import com.alezenonos.nestbaby.ui.Tab
import com.alezenonos.nestbaby.ui.account.WelcomeScreen
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest
import java.time.LocalDate
import java.time.LocalDateTime

private const val NIGHT = 0xFF14120F
private val now = LocalDateTime.of(2026, 12, 18, 3, 5)
private val book = sampleLogbook(now)

@Composable
private fun Dark(content: @Composable () -> Unit) = NestBabyTheme(dark = true) { FullScreen(content) }

/** The draft on [tab] in the dark, with a feed running and a memory for each festive touch. */
@Composable
private fun DarkApp(tab: Tab) {
    val feeding = book.add(Entry.Breastfeed(now.minusMinutes(72), YOU, Side.LEFT, null))
    val memories =
        Festive.entries.map { Memory(it.label, LocalDate.of(2026, 12, 1), YOU, "Hello.", id = it.name, festive = it) } +
            Memory("First word", LocalDate.of(2026, 12, 2), YOU, "\"Mama\", twice.", id = "word")
    val logging = Logging(InMemoryEntryStore(feeding), memories = InMemoryMemoryStore(memories))
    val access = ScreenAccess(ScreenSettings(ScreenChoice.NIGHT).summary, {}, {})
    NestBabyTheme(dark = true) {
        CompositionLocalProvider(LocalScreen provides access) {
            NestBabyApp(clock = { now }, ticking = false, start = Start(tab), logging = logging)
        }
    }
}

/** Design, Dark screen: a feed at three in the morning, with nothing bright on it. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 844)
@Composable
fun DarkTodayScreenshot() = DarkApp(Tab.TODAY)

@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 844)
@Composable
fun DarkMemoriesScreenshot() = DarkApp(Tab.MEMORIES)

/** Design, Dark screen: the Family tab's row says what is chosen. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 1050)
@Composable
fun DarkFamilyScreenshot() = DarkApp(Tab.FAMILY)

@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 844)
@Composable
fun DarkLogSheetScreenshot() = Dark { LogSheetContent(LogSheet(now, book), SheetActions(onTurn = { _, _ -> }) {}) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 1000)
@Composable
fun DarkSolidsScreenshot() = Dark { SolidsScreen(Entry.Solids(now, YOU, "Egg, Yogurt"), Shown(now, book), {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 844)
@Composable
fun DarkGrowthScreenshot() =
    Dark {
        val grown =
            book
                .add(Entry.Growth(now.minusDays(60), YOU, grams = 4200))
                .add(Entry.Growth(now, YOU, grams = 5900))
        GrowthScreen(grown, LocalDate.of(2026, 9, 14), GrowthActions({}, {}, {}), Curves(Sex.GIRL) {})
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 844)
@Composable
fun DarkWelcomeScreenshot() = Dark { WelcomeScreen({}, {}, onGoogle = {}) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 160)
@Composable
fun DarkSavedBarScreenshot() = Dark { SavedBar("Bottle saved: 120 ml", {}, {}) }

/** Design, Dark screen: the four choices, and the hours only with "Dark at night". */
@PreviewTest
@Preview(showBackground = true, backgroundColor = NIGHT, widthDp = 390, heightDp = 844)
@Composable
fun DarkAtNightScreenshot() = Dark { ScreenScreen(ScreenSettings(ScreenChoice.NIGHT), {}, {}) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun ScreenChoicesScreenshot() = NestBabyTheme { ScreenScreen(ScreenSettings(), {}, {}) }
