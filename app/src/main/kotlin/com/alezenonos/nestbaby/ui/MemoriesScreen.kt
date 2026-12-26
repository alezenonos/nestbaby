package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.logbook.AlbumMonth
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.ageAt
import com.alezenonos.nestbaby.logbook.placeOf
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.ui.exporting.CopyReminder
import com.alezenonos.nestbaby.ui.exporting.CopyReminderCard
import com.alezenonos.nestbaby.ui.theme.MemoryTint
import com.alezenonos.nestbaby.ui.theme.Muted
import com.alezenonos.nestbaby.ui.theme.Tint
import java.time.LocalDate

/**
 * The parents' own record of moments as an album: the memories of each of the [months] side by side, each under
 * the first of its [photos], whole, with how old the baby [born] then was, from the [place] scrolled to. [onOpen]
 * opens one. The [reminder] to save a copy of the photos stands above them.
 */
@Composable
internal fun MemoriesScreen(
    months: List<AlbumMonth>,
    born: LocalDate,
    photos: ShownPhotos?,
    place: AlbumPlace,
    reminder: CopyReminder? = null,
    onOpen: (Memory) -> Unit,
) {
    if (months.isEmpty()) {
        Text(
            "Nothing here yet. Add a first smile, a first word or any moment you want to keep, in your own words.",
            color = Muted,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
        return
    }
    LaunchedEffect(place.added, months) {
        place.added?.let(months::placeOf)?.let {
            place.grid.scrollToItem(if (reminder == null) it else it + 1)
            place.added = null
        }
    }
    LaunchedEffect(reminder != null) {
        // The grid stays at the memory it is on when something appears above it.
        val top = place.grid.firstVisibleItemIndex <= 1 && place.grid.firstVisibleItemScrollOffset == 0
        if (reminder != null && place.added == null && top) place.grid.scrollToItem(0)
    }
    LazyVerticalStaggeredGrid(
        // Two on a phone, more on a wide screen.
        columns = StaggeredGridCells.Adaptive(NARROWEST),
        modifier = Modifier.fillMaxWidth(),
        state = place.grid,
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 32.dp),
        verticalItemSpacing = 14.dp,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        reminder?.let {
            item(key = "reminder", span = StaggeredGridItemSpan.FullLine) { CopyReminderCard(it) }
        }
        months.forEach { month ->
            heading(month)
            items(month.memories, key = { it.id }) { memory ->
                Tile(memory, born, photos, Modifier.clickable(onClickLabel = "Open") { onOpen(memory) })
            }
        }
    }
}

private val NARROWEST = 140.dp

private fun LazyStaggeredGridScope.heading(month: AlbumMonth) =
    item(key = month.title, span = StaggeredGridItemSpan.FullLine) {
        Row(
            modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(month.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            month.age?.let {
                Text(
                    it,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MemoryTint.foreground,
                    textAlign = TextAlign.End,
                    // A long name wraps beside the month instead of pushing it out.
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

/** One memory in the album: its photo over its title, or its words on a coloured tile. */
@Composable
private fun Tile(
    memory: Memory,
    born: LocalDate,
    photos: ShownPhotos?,
    modifier: Modifier,
) {
    val added = photos?.of(memory.id).orEmpty()
    val touch = memory.festive
    val tint = touch?.tint ?: MemoryTint.takeIf { added.isEmpty() }
    val shape = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
    Column(modifier = if (tint == null) shape.then(modifier) else shape.background(tint.background).then(modifier)) {
        touch?.let { FestiveBand(it, Modifier.fillMaxWidth().height(28.dp)) }
        if (photos != null && added.isNotEmpty()) {
            val corners = if (tint == null) Modifier.clip(RoundedCornerShape(16.dp)) else Modifier
            photos.art.whole(added.first(), corners.fillMaxWidth())
        }
        Words(memory, ageAt(born, memory.date), added, tint)
    }
}

/** What a tile says: the title and the baby's [age], with the note when there is no photo to show. */
@Composable
private fun Words(
    memory: Memory,
    age: String?,
    photos: List<Photo>,
    tint: Tint?,
) {
    val alone = photos.isEmpty()
    val room = if (alone) PaddingValues(14.dp) else PaddingValues(if (tint == null) 3.dp else 10.dp, 8.dp)
    Column(Modifier.padding(room), verticalArrangement = Arrangement.spacedBy(if (alone) 6.dp else 1.dp)) {
        val size = if (alone) 17.sp else 15.sp
        if (tint != null && alone) {
            Text(memory.title, fontSize = size, fontWeight = FontWeight.Bold, color = tint.foreground)
        } else {
            Text(memory.title, fontSize = size, fontWeight = FontWeight.Bold)
        }
        if (alone && memory.note.isNotEmpty()) {
            Text(
                memory.note,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                maxLines = NOTE_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
        age?.let { Text(it, fontSize = 13.sp, color = Muted) }
        WaitingLine(photos)
    }
}

/** The lines of a note the album shows; the memory's own page has all of it. */
private const val NOTE_LINES = 6
