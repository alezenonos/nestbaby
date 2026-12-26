package com.alezenonos.nestbaby.ui.exporting

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.alezenonos.nestbaby.exporting.CopySize
import com.alezenonos.nestbaby.exporting.CopyState
import com.alezenonos.nestbaby.exporting.NOT_COPIED
import com.alezenonos.nestbaby.exporting.SavedAt
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest
import java.time.LocalDate

@Composable
private fun Screen(
    state: CopyState,
    size: CopySize = CopySize(),
) = NestBabyTheme { CopyScreen(state, "Mia", size) }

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

/** Design, "The reminder": how many photos, how many are new and about how large, before the parent picks a place. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun CopyReadyWithPhotosScreenshot() = Screen(CopyState.Ready(), CopySize(photos = 48, new = 12, bytes = 187_000_000))

/** Design, "The reminder": the app cannot see whether Drive finished sending the file, so it says to look. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun CopyDoneInDriveScreenshot() =
    Screen(CopyState.Done(1240, LocalDate.of(2026, 12, 22), photos = 48, at = SavedAt.DRIVE))

/** Design, "The reminder": a copy on the phone itself is lost with it, so it does not count. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun CopyDoneOnThisPhoneScreenshot() =
    Screen(CopyState.Done(1240, LocalDate.of(2026, 12, 22), photos = 48, at = SavedAt.THIS_PHONE, remind = true))
