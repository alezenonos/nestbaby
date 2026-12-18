package com.alezenonos.nestbaby.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.RunningFeed
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest
import java.time.LocalDateTime

private val now = LocalDateTime.of(2026, 12, 18, 16, 5)

@Composable
private fun App(
    tab: Tab,
    feed: RunningFeed? = null,
) {
    NestBabyTheme { NestBabyApp(clock = { now }, ticking = false, startTab = tab, startFeed = feed) }
}

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun TodayScreenshot() = App(Tab.TODAY, RunningFeed(now.minusSeconds(754), Side.LEFT))

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun TimelineScreenshot() = App(Tab.TIMELINE)

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun MemoriesScreenshot() = App(Tab.MEMORIES)

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun FamilyScreenshot() = App(Tab.FAMILY)

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun LogSheetScreenshot() = NestBabyTheme { LogSheetContent {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun BottleScreenshot() = NestBabyTheme { BottleScreen(now, {}) { _, _, _ -> } }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun NappyScreenshot() = NestBabyTheme { NappyScreen(now, {}) { _, _, _ -> } }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun FeedTimerScreenshot() =
    NestBabyTheme {
        FeedTimerScreen(now, RunningFeed(now.minusSeconds(754), Side.LEFT), {}, {}, {})
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun EmptyTodayScreenshot() =
    NestBabyTheme { TodayScreen(Logbook(emptyList()), emptyList(), now, null) {} }
