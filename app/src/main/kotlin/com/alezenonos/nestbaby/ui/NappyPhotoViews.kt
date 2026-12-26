package com.alezenonos.nestbaby.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.logbook.timeText
import com.alezenonos.nestbaby.photos.OLD_PHOTO_DAYS
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.photos.photosText
import com.alezenonos.nestbaby.ui.theme.HealthTint
import com.alezenonos.nestbaby.ui.theme.Muted
import com.alezenonos.nestbaby.ui.theme.NappyTint
import java.time.LocalDate

/** What the nappy form needs to know about the baby, and its place for a [photo]; null where none can be added. */
internal class NappyHelp(
    val babyName: String,
    val born: LocalDate,
    val photo: (@Composable () -> Unit)? = null,
)

/** Under a colour that is worth a call, so that nobody waits with a photo for the next visit. */
@Composable
internal fun CallTheDoctor(babyName: String) {
    Card(modifier = Modifier.fillMaxWidth(), color = HealthTint.background) {
        Text(
            "Call $babyName's doctor about this colour. Don't wait for the next visit.",
            color = HealthTint.foreground,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

/** The nappy form's photo: a button while there is none, else that there is one, for this parent and the [other]. */
@Composable
internal fun NappyPhotoField(
    hasPhoto: Boolean,
    other: String?,
    onAdd: () -> Unit,
    onTakeOff: () -> Unit,
) {
    SectionLabel("Photo (optional)")
    if (!hasPhoto) {
        OutlinedButton(onClick = onAdd) {
            Icon(painterResource(R.drawable.ic_camera), contentDescription = null, modifier = Modifier.size(20.dp))
            Text("Add a photo", fontSize = 16.sp, modifier = Modifier.padding(start = 8.dp))
        }
        return
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(R.drawable.ic_covered, NappyTint)
            Column(modifier = Modifier.weight(1f)) {
                Text("1 photo, covered", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(other?.let { "Only you and $it" } ?: "Only you", fontSize = 14.sp, color = Muted)
            }
            TextButton(onClick = onTakeOff) { Text("Take off", fontSize = 15.sp) }
        }
    }
}

/** Where a nappy's photo comes from. [onTake] is null on a phone without a camera. */
@Composable
internal fun AddNappyPhotoScreen(
    babyName: String,
    onBack: () -> Unit,
    onTake: (() -> Unit)?,
    onChoose: () -> Unit,
) {
    FormScreen("Add a photo", onBack, bottom = {}) {
        Text("Only the nappy, please, not $babyName.", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        onTake?.let {
            val where = "It goes straight into NestBaby, not into your gallery."
            PhotoSource(R.drawable.ic_camera, "Take a photo", where, it)
        }
        val where = "The original stays in your gallery, and in your cloud backup if you use one."
        PhotoSource(R.drawable.ic_picture, "Choose from this phone", where, onChoose)
    }
}

@Composable
private fun PhotoSource(
    @DrawableRes icon: Int,
    title: String,
    detail: String,
    onClick: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(icon, NappyTint)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(detail, fontSize = 15.sp, color = Muted)
            }
        }
    }
}

/** A nappy's [photo] on its own screen: covered until a tap ([onShow]), then drawn, and a tap opens it full screen. */
@Composable
internal fun NappyPhoto(
    photo: Photo,
    art: PhotoArt,
    covered: Boolean,
    onShow: () -> Unit,
    onOpen: () -> Unit,
) {
    when {
        photo.gone ->
            Text(
                "This nappy's photo is not on this phone, and we don't keep photos on our server. It may still be on " +
                    "the other parent's phone.",
                fontSize = 15.sp,
                color = Muted,
            )
        covered ->
            Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onShow), color = NappyTint.background) {
                Column(
                    modifier = Modifier.heightIn(min = 200.dp).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_covered),
                        contentDescription = null,
                        tint = NappyTint.foreground,
                        modifier = Modifier.size(30.dp),
                    )
                    Text(
                        "Tap to see the photo",
                        color = NappyTint.foreground,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        else -> {
            val open = Modifier.clickable(onClickLabel = "Open full screen", onClick = onOpen)
            art.whole(photo, Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).then(open))
        }
    }
    WaitingLine(listOf(photo))
}

/** On the Timeline's nappies: opens the list for the doctor. */
@Composable
internal fun NappyPhotosRow(onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick), color = NappyTint.background) {
        Row(
            modifier = Modifier.heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val tint = NappyTint.foreground
            Icon(painterResource(R.drawable.ic_camera), null, tint = tint, modifier = Modifier.size(22.dp))
            Text(
                "Nappies with a photo",
                color = tint,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Icon(painterResource(R.drawable.ic_chevron), null, tint = tint, modifier = Modifier.size(18.dp))
        }
    }
}

/** The [nappies] with a photo, each photo in view, to go through with the doctor; a tap on one calls [onOpen]. */
@Composable
internal fun NappyPhotosScreen(
    nappies: List<Entry.Nappy>,
    photos: ShownPhotos,
    onBack: () -> Unit,
    onOpen: (Photo) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back") }
            Text("Nappies with a photo", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        }
        LazyColumn(
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { Text("Newest first, to show the doctor.", fontSize = 16.sp, color = Muted) }
            items(nappies, key = { it.id }) { nappy ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        photos.of(nappy.id).firstOrNull()?.let { photo ->
                            if (photo.gone) {
                                Text(
                                    "The photo is not on this phone.",
                                    color = Muted,
                                    modifier = Modifier.padding(start = 14.dp, top = 12.dp),
                                )
                            } else {
                                val open = Modifier.clickable(onClickLabel = "Open full screen") { onOpen(photo) }
                                photos.art.whole(photo, Modifier.fillMaxWidth().then(open))
                            }
                        }
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                            Text(whenText(nappy), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text(nappy.detail, fontSize = 15.sp, color = Muted)
                        }
                    }
                }
            }
        }
    }
}

/** "Sat 26-12-2026, 08:10". */
internal fun whenText(entry: Entry): String {
    val day =
        entry.at.dayOfWeek.name
            .take(DAY_LETTERS)
            .lowercase()
            .replaceFirstChar { it.uppercase() }
    return "$day ${dateText(entry.at.toLocalDate())}, ${timeText(entry.at)}"
}

private const val DAY_LETTERS = 3

/** Asks whether [count] old nappy photos can go. */
@Composable
internal fun OldPhotosCard(
    count: Int,
    onDelete: () -> Unit,
    onKeep: () -> Unit,
) {
    val one = count == 1
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val over = "over $OLD_PHOTO_DAYS days old"
            Text(
                if (one) "1 nappy photo is $over" else "$count nappy photos are $over",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            val stays = if (one) "Still need it? The nappy stays" else "Still need them? The nappies stay"
            Text("$stays in the log either way.", fontSize = 15.sp)
            Button(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                Text(if (one) "Delete the photo" else "Delete the ${photosText(count)}", fontSize = 16.sp)
            }
            TextButton(onClick = onKeep, modifier = Modifier.fillMaxWidth()) {
                Text(if (one) "Keep it" else "Keep them", fontSize = 16.sp)
            }
        }
    }
}
