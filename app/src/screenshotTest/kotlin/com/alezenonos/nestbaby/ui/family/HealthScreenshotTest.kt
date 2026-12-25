package com.alezenonos.nestbaby.ui.family

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.alezenonos.nestbaby.logbook.HealthItem
import com.alezenonos.nestbaby.logbook.HealthKind
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest
import java.time.LocalDate

private val egg =
    HealthItem(HealthKind.ALLERGY, "Egg", "Hives around the mouth. Call Alex straight away.", shared = true, id = "1")
private val penicillin = HealthItem(HealthKind.ALLERGY, "Penicillin", "Tell the pharmacist.", shared = true, id = "2")
private val rash =
    HealthItem(
        kind = HealthKind.CONDITION,
        name = "Nappy rash",
        cream = "Barrier cream",
        creamWhen = "At every nappy change",
        shared = true,
        id = "3",
    )
private val drySkin = HealthItem(HealthKind.CONDITION, "Dry skin", shared = false, id = "4")
private val reflux =
    HealthItem(HealthKind.CONDITION, "Reflux", shared = false, endedOn = LocalDate.of(2026, 11, 30), id = "5")

@Composable
private fun Profile(items: List<HealthItem>) =
    NestBabyTheme { HealthProfileScreen(items, LocalDate.of(2026, 12, 20), {}, HealthActions()) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun HealthProfileEmptyScreenshot() = Profile(emptyList())

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1300)
@Composable
fun HealthProfileScreenshot() = Profile(listOf(egg, penicillin, rash, drySkin, reflux))

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun HealthProfileAllergiesHiddenScreenshot() = Profile(listOf(egg.copy(shared = false)))

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun HealthProfileOneAllergyHiddenScreenshot() = Profile(listOf(egg, penicillin.copy(shared = false)))

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun AddAllergyScreenshot() =
    NestBabyTheme { HealthItemScreen(HealthItem(HealthKind.ALLERGY, "", shared = true), {}, null) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun EditConditionScreenshot() = NestBabyTheme { HealthItemScreen(rash, {}, {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun PastConditionScreenshot() = NestBabyTheme { HealthItemScreen(reflux, {}, {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 320, heightDp = 1500, fontScale = 2f)
@Composable
fun HealthProfileLargeTextScreenshot() = Profile(listOf(egg, rash))
