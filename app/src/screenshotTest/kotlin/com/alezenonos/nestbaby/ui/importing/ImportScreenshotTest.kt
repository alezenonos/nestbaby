package com.alezenonos.nestbaby.ui.importing

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.alezenonos.nestbaby.importing.ImportBatch
import com.alezenonos.nestbaby.importing.ImportState
import com.alezenonos.nestbaby.importing.ImportStep
import com.alezenonos.nestbaby.importing.ImportSummary
import com.alezenonos.nestbaby.importing.LikelyDouble
import com.alezenonos.nestbaby.importing.NOT_AN_EXPORT
import com.alezenonos.nestbaby.logbook.DoseUnit
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Milk
import com.alezenonos.nestbaby.logbook.NappyKind
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest
import java.time.LocalDateTime
import java.time.ZoneId

private val summary =
    ImportSummary(
        babyInFile = "Mia",
        counts = listOf("Bottles" to 210, "Nappies" to 340, "Vaccines" to 4, "Growth" to 9, "Memories" to 12),
        alreadyHere = 0,
        comingBack = 0,
        leftOut = listOf("sleep, not brought in yet" to 31),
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

private val ten = LocalDateTime.of(2026, 12, 25, 10, 0)
private val fileBottle = Entry.Bottle(ten.plusMinutes(5), YOU, 120, Milk.FORMULA)
private val fileNappy = Entry.Nappy(ten.minusHours(2), YOU, NappyKind.DIRTY, rash = false)
private val fileDose = Entry.Medicine(ten.minusHours(3), YOU, "Paracetamol", "2.5", DoseUnit.ML)

/** Three new records look like ones already in the log; the parent has unticked one of them. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun ImportDoublesScreenshot() =
    Screen(
        ImportState(
            ImportStep.Summary(
                summary.copy(
                    counts = listOf("Bottles" to 8, "Nappies" to 6, "Medicines" to 1),
                    leftOut = emptyList(),
                    photos = 0,
                    doubles =
                        listOf(
                            LikelyDouble("a", fileBottle, fileBottle.copy(at = ten, millilitres = 110), saysMilk = true),
                            LikelyDouble("b", fileNappy, fileNappy.copy(at = ten.minusMinutes(108)), saysMilk = true),
                            LikelyDouble("c", fileDose, fileDose.copy(at = ten.minusMinutes(178)), saysMilk = true),
                        ),
                    separate = setOf("b"),
                ),
            ),
        ),
    )

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun ImportDoneScreenshot() = Screen(ImportState(ImportStep.Done(added = 566, broughtBack = 0)))
