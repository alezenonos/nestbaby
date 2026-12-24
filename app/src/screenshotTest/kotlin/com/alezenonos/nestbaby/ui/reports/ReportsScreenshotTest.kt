package com.alezenonos.nestbaby.ui.reports

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.Preview
import com.alezenonos.nestbaby.family.FamilyMember
import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.reminders.KeyValues
import com.alezenonos.nestbaby.reports.Part
import com.alezenonos.nestbaby.reports.PhoneFacts
import com.alezenonos.nestbaby.reports.ReportQueue
import com.alezenonos.nestbaby.reports.ReportWriter
import com.alezenonos.nestbaby.reports.Reports
import com.alezenonos.nestbaby.reports.ReportsState
import com.alezenonos.nestbaby.reports.WeekCount
import com.alezenonos.nestbaby.reports.readable
import com.alezenonos.nestbaby.ui.FamilyScreen
import com.alezenonos.nestbaby.ui.FamilyTab
import com.alezenonos.nestbaby.ui.FeedCardActions
import com.alezenonos.nestbaby.ui.Invites
import com.alezenonos.nestbaby.ui.Shown
import com.alezenonos.nestbaby.ui.TodayScreen
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

private const val NUMBER = "7c1f09a2b35de846"

private val now = LocalDateTime.of(2026, 12, 18, 16, 5)

/** The phone's settings, holding [kept]. */
private class Kept(
    private val kept: MutableMap<String, String>,
) : KeyValues {
    override fun get(key: String): String? = kept[key]

    override fun put(
        key: String,
        value: String?,
    ) {
        if (value == null) kept.remove(key) else kept[key] = value
    }

    override fun clear() = kept.clear()
}

/** [content] on a parent's phone whose report settings are [kept]. */
@Composable
private fun WithReports(
    vararg kept: Pair<String, String>,
    content: @Composable () -> Unit,
) {
    val writer = ReportWriter("key", PhoneFacts("0.1.0", "16", "Google", "Pixel 9"))
    val reports = Reports(Kept(mutableMapOf(*kept)), ReportQueue(File("none")), writer)
    reports.signedIn(isParent = true)
    NestBabyTheme { CompositionLocalProvider(LocalReports provides ReportsAccess(reports, {}, {}), content = content) }
}

/** Asked once, a week after the app was first opened. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun TodayAskingAboutReportsScreenshot() =
    WithReports("first_day" to "2026-01-01") {
        TodayScreen(Shown(now, Logbook(emptyList())), FeedCardActions({}, {}, {}), {})
    }

private fun family(role: String): FamilyTab {
    val me = FamilyMember("alex", "Alex", role, LocalDate.of(2026, 10, 2))
    val view = FamilyView("alex", "f1", "c1", "Mia", LocalDate.of(2026, 10, 1), isOwner = role == "parent", listOf(me))
    return FamilyTab(view, Invites({}, {}), {})
}

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1500)
@Composable
fun FamilyWithReportsOnScreenshot() =
    WithReports("answered" to "yes", "crashes" to "yes", "number" to NUMBER) { FamilyScreen(family("parent")) }

/** A guest is never asked, and their phone sends nothing. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1500)
@Composable
fun FamilyOfAGuestWithReportsScreenshot() = WithReports { FamilyScreen(family("guest")) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1100)
@Composable
fun ReportsOffScreenshot() = NestBabyTheme { ReportsScreen(ReportsState(), {}) { _, _ -> } }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1700)
@Composable
fun ReportsOnScreenshot() =
    NestBabyTheme {
        val writer = ReportWriter("key", PhoneFacts("0.1.0", "16", "Google", "Pixel 9"))
        val place = StackTraceElement("com.alezenonos.nestbaby.ui.BottleFormKt", "BottleScreen", "BottleForm.kt", 88)
        val error = IllegalStateException().apply { stackTrace = arrayOf(place) }
        val crash = writer.crash(NUMBER, error, closed = true, Instant.parse("2026-12-17T21:04:00Z"))
        val monday = LocalDate.of(2026, 12, 7)
        val week = WeekCount.of(monday).opened(monday).used(Part.REMINDERS).left(Part.GROWTH)
        val state =
            ReportsState(
                crashes = true,
                usage = true,
                number = NUMBER,
                lastCrash = readable(crash, ZoneOffset.UTC),
                lastSummary = readable(writer.summary(NUMBER, week), ZoneOffset.UTC),
            )
        ReportsScreen(state, {}) { _, _ -> }
    }

/** The phone's largest font size (200%): the question and its three answers still fit the width. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844, fontScale = 2f)
@Composable
fun ReportsCardLargestFontScreenshot() = NestBabyTheme { ReportsCard({}) { _, _ -> } }
