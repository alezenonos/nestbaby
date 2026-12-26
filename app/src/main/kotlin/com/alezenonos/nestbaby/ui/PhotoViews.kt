package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.photos.OldPhotos
import com.alezenonos.nestbaby.photos.PHOTO_LIMIT
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.photos.PhotoDraft
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.ui.theme.CardFill
import com.alezenonos.nestbaby.ui.theme.Ink
import com.alezenonos.nestbaby.ui.theme.MemoryTint
import com.alezenonos.nestbaby.ui.theme.Muted
import java.time.LocalDate

/**
 * Draws the pictures: a [saved] photo at a size, one [whole] across the width in its own shape, and one just
 * [picked] by its address, cut to fit or [pickedWhole]. Tests draw plain colours.
 */
internal class PhotoArt(
    val saved: @Composable (Photo, PhotoSize, Modifier) -> Unit,
    val whole: @Composable (Photo, Modifier) -> Unit,
    val picked: @Composable (String, Modifier) -> Unit,
    val pickedWhole: @Composable (String, Modifier) -> Unit,
)

/**
 * What the parent does to nappies' photos: [change] saves a nappy's draft, [drop] gives up a picture not saved,
 * [canAdd] tells whether one can be added now, and [old] keeps whether to ask about old ones.
 */
internal class NappyChanges(
    val change: (entryId: String, PhotoDraft) -> Unit = { _, _ -> },
    val drop: (String) -> Unit = {},
    val canAdd: suspend () -> Boolean = { true },
    val old: OldPhotos? = null,
)

/** What the nappy form needs to know about the baby, and its place for a [photo]; null where none can be added. */
internal class NappyHelp(
    val babyName: String,
    val born: LocalDate,
    val photo: (@Composable () -> Unit)? = null,
)

/**
 * The family's photos as the screens show them: [saved] by the memory's or nappy's id, drawn by [art], with
 * [nappies] for changes to a nappy's. [change] saves what the parent did to a memory's photos, and [picture] gives
 * one as an image file, null when it cannot be had.
 */
internal class ShownPhotos(
    val saved: Map<String, List<Photo>>,
    val art: PhotoArt,
    val picture: suspend (Photo, PhotoSize) -> ByteArray? = { _, _ -> null },
    val nappies: NappyChanges = NappyChanges(),
    val change: (memoryId: String, PhotoDraft) -> Unit = { _, _ -> },
) {
    fun of(recordId: String?): List<Photo> = saved[recordId].orEmpty()
}

/**
 * A memory's photos on its form: those [saved] and picked, the first one large and whole as on the memory's page,
 * each with a button to take it off, and a button to add one.
 */
@Composable
internal fun PhotoFields(
    saved: List<Photo>,
    draft: PhotoDraft,
    art: PhotoArt,
    onAdd: () -> Unit,
    onChange: (PhotoDraft) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val tiles =
            draft.left(saved).map { photo ->
                val remove = { onChange(draft.remove(photo.id)) }
                Tile(remove, { art.whole(photo, it) }) { art.saved(photo, PhotoSize.SMALL, it) }
            } +
                draft.picked.map { address ->
                    val remove = { onChange(draft.unpick(address)) }
                    Tile(remove, { art.pickedWhole(address, it) }) { art.picked(address, it) }
                }
        SectionLabel(if (tiles.size > 1) "Photos" else "Photo")
        MainPhotoFirst(tiles)
        if (draft.room(saved) > 0) {
            val another = if (tiles.isEmpty()) "+ Add photo" else "+ Add another photo"
            OutlinedButton(onClick = onAdd) { Text(another, fontSize = 16.sp) }
        } else {
            Text("A memory can have up to $PHOTO_LIMIT photos.", fontSize = 14.sp, color = Muted)
        }
    }
}

/** A photo on the form: drawn [whole] or [small], and what taking it off does. */
private class Tile(
    val onRemove: () -> Unit,
    val whole: @Composable (Modifier) -> Unit,
    val small: @Composable (Modifier) -> Unit,
)

/** The first of [photos] large and whole, and the others small in a row under it. */
@Composable
private fun MainPhotoFirst(photos: List<Tile>) {
    if (photos.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        photos.first().let { Removable(Modifier.fillMaxWidth(), it.onRemove, it.whole) }
        SmallPhotos(
            photos.drop(1).map { photo ->
                { tile -> Removable(tile, photo.onRemove) { photo.small(it.fillMaxSize()) } }
            },
        )
    }
}

/** [photos] small, side by side. */
@Composable
private fun SmallPhotos(photos: List<@Composable (Modifier) -> Unit>) {
    // More than the limit only from before it was three.
    photos.chunked(PHOTO_LIMIT - 1).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { it(Modifier.weight(1f).aspectRatio(PHOTO_SHAPE)) }
            repeat(PHOTO_LIMIT - 1 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun Removable(
    modifier: Modifier,
    onRemove: () -> Unit,
    picture: @Composable (Modifier) -> Unit,
) {
    Box(modifier) {
        picture(Modifier.clip(RoundedCornerShape(14.dp)))
        IconButton(onClick = onRemove, modifier = Modifier.align(Alignment.TopEnd)) {
            Icon(
                painterResource(R.drawable.ic_close),
                contentDescription = "Take this photo off",
                tint = Ink,
                modifier = Modifier.background(CardFill, CircleShape).padding(4.dp).size(18.dp),
            )
        }
    }
}

/**
 * A memory's photos on its own page, the first one whole from edge to edge; a tap on one calls [onOpen] with its
 * place.
 */
@Composable
internal fun PhotoColumn(
    photos: List<Photo>,
    art: PhotoArt,
    onOpen: (Int) -> Unit,
) {
    if (photos.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val open = { place: Int -> Modifier.clickable(onClickLabel = "Open full screen") { onOpen(place) } }
        art.whole(photos.first(), Modifier.fillMaxWidth().then(open(0)))
        if (photos.size == 1 && !photos.first().let { it.waiting || it.gone }) return@Column
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SmallPhotos(
                photos.drop(1).mapIndexed { i, photo ->
                    { art.saved(photo, PhotoSize.SMALL, it.clip(RoundedCornerShape(16.dp)).then(open(i + 1))) }
                },
            )
            WaitingLine(photos)
            GoneLine(photos)
        }
    }
}

/** Says how a photo of [photos] that is no longer on this phone can come back. */
@Composable
private fun GoneLine(photos: List<Photo>) {
    val gone = photos.count { it.gone }
    if (gone == 0) return
    val (lead, them) = if (gone == 1) "1 photo is" to "it" else "$gone photos are" to "them"
    Text(
        "$lead not on this phone, and we don't keep photos on our server. To bring $them back, open \"Bring in " +
            "your history\" on the Family tab, with a copy you saved or one from the other parent's phone.",
        fontSize = 13.sp,
        color = Muted,
    )
}

/** Says that a photo of [photos] is still only on this phone. */
@Composable
internal fun WaitingLine(photos: List<Photo>) {
    if (photos.any { it.waiting }) Text("Waiting to upload", fontSize = 13.sp, color = Muted)
}

/** [photos] over the whole screen, one at a time from the one at [first]; a swipe shows the next. */
@Composable
internal fun PhotoViewer(
    photos: List<Photo>,
    first: Int,
    art: PhotoArt,
    onClose: () -> Unit,
) {
    val pager = rememberPagerState(first) { photos.size }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(pager, key = { photos[it].id }) { place ->
            art.saved(photos[place], PhotoSize.FULL, Modifier.fillMaxSize())
        }
        Row(Modifier.safeDrawingPadding().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    contentDescription = "Close",
                    tint = Color.White,
                    // A dark disc, so the cross shows over a bright picture.
                    modifier = Modifier.background(Shade, CircleShape).padding(6.dp),
                )
            }
            if (photos.size > 1) {
                Text(
                    "${pager.currentPage + 1} of ${photos.size}",
                    color = Color.White,
                    fontSize = 15.sp,
                    modifier = Modifier.background(Shade, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/** What stands in for a picture that is not on this phone yet. */
@Composable
internal fun PhotoPlaceholder(modifier: Modifier) {
    Box(modifier.background(MemoryTint.background), contentAlignment = Alignment.Center) {
        Icon(
            painterResource(R.drawable.ic_star),
            contentDescription = "Photo not here yet",
            tint = MemoryTint.foreground,
            modifier = Modifier.size(32.dp),
        )
    }
}

/** Width over height of a photo that is cut to fit a row, and of one whose own shape is not known yet. */
internal const val PHOTO_SHAPE = 4f / 3f

private val Shade = Color(0x99000000)
