package com.alezenonos.nestbaby.ui.printing

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.printing.PrintChoice
import com.alezenonos.nestbaby.printing.PrintPicks
import com.alezenonos.nestbaby.printing.printLabel
import com.alezenonos.nestbaby.printing.toPrint
import com.alezenonos.nestbaby.ui.FullScreen
import com.alezenonos.nestbaby.ui.IconTile
import com.alezenonos.nestbaby.ui.SaveButton
import com.alezenonos.nestbaby.ui.Shown
import com.alezenonos.nestbaby.ui.ShownPhotos
import com.alezenonos.nestbaby.ui.theme.MemoryTint
import com.alezenonos.nestbaby.ui.theme.Muted
import com.alezenonos.nestbaby.ui.tint

/** Choosing which memories of [shown] to print, over the tabs. */
@Composable
internal fun PrintHost(
    shown: Shown,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val today = shown.now.toLocalDate()
    var picks by rememberSaveable { mutableStateOf(PrintPicks()) }
    val printer = rememberMemoryPrinter(shown)
    FullScreen {
        val ticked = picks.ticked(shown.memories, today)
        val actions =
            PrintActions(
                onBack = onBack,
                onChoice = { picks = picks.choose(it) },
                onToggle = { picks = picks.toggle(it.id, shown.memories, today) },
                onPrint = { printer?.print(shown.memories.toPrint(ticked)) },
            )
        PrintScreen(shown.memories, shown.photos, Ticks(picks.choice, ticked), printer?.busy == true, actions)
    }
    printer?.let { AskAboutMissing(it) }
}

/** What is chosen to print: the [choice], and the [ids] of the memories it ticks. */
internal class Ticks(
    val choice: PrintChoice,
    val ids: Set<String>,
)

/** What the screen that chooses memories to print can do. */
internal class PrintActions(
    val onBack: () -> Unit,
    val onChoice: (PrintChoice) -> Unit,
    val onToggle: (Memory) -> Unit,
    val onPrint: () -> Unit,
)

/** The [memories], each with a box to tick, and one button that prints them; [busy] while photos are fetched. */
@Composable
internal fun PrintScreen(
    memories: List<Memory>,
    photos: ShownPhotos?,
    ticks: Ticks,
    busy: Boolean,
    actions: PrintActions,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.height(64.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = actions.onBack) {
                Icon(painterResource(R.drawable.ic_back), contentDescription = "Back")
            }
            Text("Print memories", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        }
        FlowRow(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrintChoice.entries.forEach { choice ->
                FilterChip(
                    selected = choice == ticks.choice,
                    onClick = { actions.onChoice(choice) },
                    label = { Text(choice.label(memories.size), fontSize = 15.sp) },
                )
            }
        }
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(memories, key = { it.id }) { memory ->
                TickRow(memory, photos, memory.id in ticks.ids) { actions.onToggle(memory) }
            }
        }
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("One memory a page. Next, pick the printer and paper, or save a PDF.", fontSize = 14.sp, color = Muted)
            val label = if (busy) "Getting the photos…" else printLabel(ticks.ids.size)
            SaveButton(label, enabled = ticks.ids.isNotEmpty() && !busy, onClick = actions.onPrint)
        }
    }
}

private fun PrintChoice.label(count: Int): String =
    when (this) {
        PrintChoice.ALL -> "All $count"
        PrintChoice.YEAR -> "Last 12 months"
        PrintChoice.PICKED -> "Choose"
    }

@Composable
private fun TickRow(
    memory: Memory,
    photos: ShownPhotos?,
    ticked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .toggleable(ticked, role = Role.Checkbox) { onToggle() }
                .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val photo = photos?.of(memory.id)?.firstOrNull()
        if (photo == null) {
            IconTile(R.drawable.ic_star, memory.festive?.tint ?: MemoryTint, 52.dp)
        } else {
            photos.art.saved(photo, PhotoSize.SMALL, Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                memory.title,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(dateText(memory.date), fontSize = 13.sp, color = Muted)
        }
        // The row takes the tap, and says it is a box to tick.
        Checkbox(checked = ticked, onCheckedChange = null)
    }
}
