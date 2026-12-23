package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import com.alezenonos.nestbaby.photos.PHOTO_LIMIT
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.photos.PhotoDraft
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.ui.theme.Ink
import com.alezenonos.nestbaby.ui.theme.MemoryTint
import com.alezenonos.nestbaby.ui.theme.Muted

/** Draws the pictures: a [saved] photo at a size, and one just [picked] by its address. Tests draw plain colours. */
internal class PhotoArt(
    val saved: @Composable (Photo, PhotoSize, Modifier) -> Unit,
    val picked: @Composable (String, Modifier) -> Unit,
)

/**
 * The family's photos as the screens show them: [saved] by the memory's id, drawn by [art]. [change] saves
 * what the parent did to a memory's photos.
 */
internal class ShownPhotos(
    private val saved: Map<String, List<Photo>>,
    val art: PhotoArt,
    val change: (memoryId: String, PhotoDraft) -> Unit = { _, _ -> },
) {
    fun of(memoryId: String?): List<Photo> = saved[memoryId].orEmpty()
}

/** A memory's photos on its form: those [saved] and picked, each with a button to take it off, and "+ Add photo". */
@Composable
internal fun PhotoFields(
    saved: List<Photo>,
    draft: PhotoDraft,
    art: PhotoArt,
    onAdd: () -> Unit,
    onChange: (PhotoDraft) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("Photos")
        val gap = Arrangement.spacedBy(10.dp)
        FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
            draft.left(saved).forEach { photo ->
                Removable({ onChange(draft.remove(photo.id)) }) { art.saved(photo, PhotoSize.SMALL, it) }
            }
            draft.picked.forEach { address ->
                Removable({ onChange(draft.unpick(address)) }) { art.picked(address, it) }
            }
        }
        if (draft.room(saved) > 0) {
            OutlinedButton(onClick = onAdd) { Text("+ Add photo", fontSize = 16.sp) }
        } else {
            Text("A memory can have up to $PHOTO_LIMIT photos.", fontSize = 14.sp, color = Muted)
        }
    }
}

@Composable
private fun Removable(
    onRemove: () -> Unit,
    picture: @Composable (Modifier) -> Unit,
) {
    Box(Modifier.size(104.dp)) {
        picture(Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)))
        IconButton(onClick = onRemove, modifier = Modifier.align(Alignment.TopEnd)) {
            Icon(
                painterResource(R.drawable.ic_close),
                contentDescription = "Take this photo off",
                tint = Ink,
                modifier = Modifier.background(Color.White, CircleShape).padding(4.dp).size(18.dp),
            )
        }
    }
}

/** A memory's photos on its own page, one under the other; a tap on one calls [onOpen] with its place. */
@Composable
internal fun PhotoColumn(
    photos: List<Photo>,
    art: PhotoArt,
    onOpen: (Int) -> Unit,
) {
    if (photos.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        photos.forEachIndexed { place, photo ->
            val shape = Modifier.fillMaxWidth().aspectRatio(PHOTO_SHAPE).clip(RoundedCornerShape(16.dp))
            art.saved(photo, PhotoSize.SMALL, shape.clickable(onClickLabel = "Open full screen") { onOpen(place) })
        }
        WaitingLine(photos)
        GoneLine(photos)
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

/** Width over height of a photo in a list. */
internal const val PHOTO_SHAPE = 4f / 3f

private val Shade = Color(0x99000000)
