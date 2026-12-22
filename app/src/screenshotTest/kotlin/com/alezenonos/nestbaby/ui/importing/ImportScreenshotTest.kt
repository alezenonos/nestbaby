package com.alezenonos.nestbaby.ui.importing

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.alezenonos.nestbaby.importing.ImportBatch
import com.alezenonos.nestbaby.importing.ImportState
import com.alezenonos.nestbaby.importing.ImportStep
import com.alezenonos.nestbaby.importing.ImportSummary
import com.alezenonos.nestbaby.importing.NOT_AN_EXPORT
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest
import java.time.ZoneId

private val summary =
    ImportSummary(
        babyInFile = "Mia",
        counts = listOf("Bottles" to 210, "Nappies" to 340, "Vaccines" to 4, "Memories" to 12),
        alreadyHere = 0,
        comingBack = 0,
        leftOut = listOf("sleep, not brought in yet" to 31, "growth, not brought in yet" to 9),
        photos = 11,
        unsaidMilk = 0,
    )

private val earlier =
    listOf(
        ImportBatch("i2", "f", "u", "2026-12-20T10:00:00Z", records = 41),
        ImportBatch("i1", "f", "u", "2026-11-20T10:00:00Z", undoneAt = "2026-11-21T10:00:00Z", records = 5105),
    )

@Composable
private fun Screen(
    state: ImportState,
    imports: List<ImportBatch> = emptyList(),
) = NestBabyTheme { ImportScreen(state, imports, "Mia", ImportActions(), ZoneId.of("Asia/Nicosia")) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun ImportChooseScreenshot() = Screen(ImportState())

/** A file that is not an export, chosen by a parent who has brought files in before. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun ImportEarlierScreenshot() = Screen(ImportState(message = NOT_AN_EXPORT), earlier)

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun ImportSummaryScreenshot() = Screen(ImportState(ImportStep.Summary(summary)))

/** A newer file: most of it is here already, and some bottles do not say which milk. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun ImportAgainScreenshot() =
    Screen(
        ImportState(
            ImportStep.Summary(
                summary.copy(counts = listOf("Bottles" to 8), alreadyHere = 558, comingBack = 41, unsaidMilk = 3),
            ),
        ),
    )

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun ImportDoneScreenshot() = Screen(ImportState(ImportStep.Done(added = 566, broughtBack = 0)))
