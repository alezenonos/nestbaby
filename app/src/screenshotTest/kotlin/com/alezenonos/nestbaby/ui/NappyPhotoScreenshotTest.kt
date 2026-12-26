package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.alezenonos.nestbaby.logbook.Colour
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.NappyKind
import com.alezenonos.nestbaby.logbook.Texture
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.photos.NO_KEY_YET
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest
import java.time.LocalDate
import java.time.LocalDateTime

private val now = LocalDateTime.of(2026, 12, 18, 14, 0)
private val born = LocalDate.of(2026, 10, 1)
private val red =
    Entry.Nappy(
        now.minusHours(2),
        YOU,
        NappyKind.DIRTY,
        rash = false,
        id = "red",
        texture = Texture.SLIMY,
        colour = Colour.RED,
    )
private val wet = Entry.Nappy(now.minusHours(4), "Sam", NappyKind.WET, rash = false, id = "wet")
private val pale =
    red.copy(at = now.minusDays(3), by = "Sam", id = "pale", colour = Colour.GREY, note = "After the new formula.")
private val art =
    PhotoArt(
        saved = { _, _, modifier -> Box(modifier.background(Color(0xFFC9D5DC))) },
        whole = { _, modifier -> Box(modifier.aspectRatio(PHOTO_SHAPE).background(Color(0xFFC9D5DC))) },
        picked = { _, _ -> },
        pickedWhole = { _, _ -> },
    )
private val photos =
    ShownPhotos(
        mapOf(
            red.id to listOf(Photo("p1", red.id)),
            pale.id to listOf(Photo("p2", pale.id, here = false, gone = true)),
        ),
        art,
    )

/** Design: under texture and colour, the note on a colour worth a call, and a small button for one photo. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1000)
@Composable
fun NappyWithRedAndNoPhotoScreenshot() =
    NestBabyTheme {
        val help = NappyHelp("Mia", born) { NappyPhotoField(false, "Sam", {}) {} }
        NappyScreen(red, now, {}, help) {}
    }

/** Design: once there is a photo it stays covered on the form, says who sees it and can be taken off. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 260)
@Composable
fun NappyPhotoCoveredOnFormScreenshot() =
    NestBabyTheme {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NappyPhotoField(true, "Sam", {}) {}
            NappyPhotoField(true, null, {}) {}
        }
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 500)
@Composable
fun AddNappyPhotoScreenshot() = NestBabyTheme { AddNappyPhotoScreen("Mia", {}, onTake = {}) {} }

/** The phone's largest font size: nothing is cut off. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1000, fontScale = 2f)
@Composable
fun AddNappyPhotoLargestFontScreenshot() = NestBabyTheme { AddNappyPhotoScreen("Mia", {}, onTake = {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 550)
@Composable
fun AddNappyPhotoNoKeyScreenshot() =
    NestBabyTheme { AddNappyPhotoScreen("Mia", {}, onTake = {}, problem = NO_KEY_YET) {} }

@Composable
private fun NappyPage(
    photo: Photo,
    covered: Boolean,
) = NestBabyTheme {
    val shows = @Composable { NappyPhoto(photo, art, covered, {}) {} }
    EntryScreen(red, {}, EntryChange({}, {}), photo = EntryPhoto(shows) {})
}

/** Design: covered in the log until a tap, with a way to delete the photo and keep the nappy. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun NappyPhotoCoveredScreenshot() = NappyPage(Photo("p1", red.id), covered = true)

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun NappyPhotoShownScreenshot() = NappyPage(Photo("p1", red.id, waiting = true), covered = false)

/** A new phone does not have the photo, and no saved copy does either. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun NappyPhotoGoneScreenshot() = NappyPage(Photo("p1", red.id, here = false, gone = true), covered = true)

/** Design: the question about old photos on top, and a camera mark on the nappies that have one. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun TimelineWithNappyPhotosScreenshot() =
    NestBabyTheme {
        val marks = TimelinePhotos(setOf(red.id, pale.id), {}) { OldPhotosCard(2, {}) {} }
        TimelineScreen(Logbook(listOf(red, wet, pale)), now.toLocalDate(), marks) {}
    }

/** The question for one photo, and the row under the Nappies filter that opens the list. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 340)
@Composable
fun OldPhotoAndListRowScreenshot() =
    NestBabyTheme {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OldPhotosCard(1, {}) {}
            NappyPhotosRow {}
        }
    }

/** Design: the list for the doctor shows each photo at once, with the day, time, texture, colour and rash. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun NappyPhotosListScreenshot() = NestBabyTheme { NappyPhotosScreen(listOf(red, pale), photos, {}) {} }
