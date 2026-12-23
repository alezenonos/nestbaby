package com.alezenonos.nestbaby.ui.exporting

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.alezenonos.nestbaby.exporting.CopyState
import com.alezenonos.nestbaby.exporting.NOT_COPIED
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest
import java.time.LocalDate

@Composable
private fun Screen(state: CopyState) = NestBabyTheme { CopyScreen(state, "Mia") }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun CopyReadyScreenshot() = Screen(CopyState.Ready())

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun CopyFailedScreenshot() = Screen(CopyState.Ready(NOT_COPIED))

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun CopyDoneScreenshot() = Screen(CopyState.Done(1240, LocalDate.of(2026, 12, 22)))

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun CopyGettingPhotosScreenshot() = Screen(CopyState.Saving(photo = 3, of = 12))

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun CopyDoneWithPhotosScreenshot() =
    Screen(CopyState.Done(1240, LocalDate.of(2026, 12, 22), photos = 11, missing = 1))
