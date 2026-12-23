package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.ui.theme.MemoryTint
import com.alezenonos.nestbaby.ui.theme.Muted

/**
 * The parents' own record of moments, newest first, each under the first of its [photos]: [onAdd] writes one
 * and [onOpen] opens one.
 */
@Composable
internal fun MemoriesScreen(
    memories: List<Memory>,
    photos: ShownPhotos?,
    onAdd: () -> Unit,
    onOpen: (Memory) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "Your own record of moments, in your words. No checklists, no judging whether a baby is on track.",
                color = Muted,
                fontSize = 14.sp,
            )
        }
        item { SaveButton("+ Memory", onClick = onAdd) }
        items(memories, key = { it.id }) { memory ->
            Card(modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Open") { onOpen(memory) }) {
                MemoryCard(memory, photos)
            }
        }
    }
}

@Composable
private fun MemoryCard(
    memory: Memory,
    photos: ShownPhotos?,
) = Column {
    val added = photos?.of(memory.id).orEmpty()
    if (photos != null && added.isNotEmpty()) {
        photos.art.saved(added.first(), PhotoSize.SMALL, Modifier.fillMaxWidth().aspectRatio(CARD_SHAPE))
    }
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(R.drawable.ic_star, MemoryTint)
            Column(modifier = Modifier.weight(1f)) {
                Text(memory.title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(dateText(memory.date), fontSize = 13.sp, color = Muted)
            }
            ByBadge(memory.by)
        }
        if (memory.note.isNotEmpty()) Text(memory.note, fontSize = 14.sp, lineHeight = 20.sp)
        WaitingLine(added)
    }
}

/** Width over height of the photo across a card: flatter than the photo itself, to keep the list short. */
private const val CARD_SHAPE = 16f / 9f
