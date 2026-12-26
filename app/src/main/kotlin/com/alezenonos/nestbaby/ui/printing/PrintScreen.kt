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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.alezenonos.nestbaby.printing.PrintKind
import com.alezenonos.nestbaby.printing.PrintPicks
import com.alezenonos.nestbaby.printing.firstYearTitle
import com.alezenonos.nestbaby.printing.printLabel
import com.alezenonos.nestbaby.printing.toPrint
import com.alezenonos.nestbaby.ui.FullScreen
import com.alezenonos.nestbaby.ui.IconTile
import com.alezenonos.nestbaby.ui.SaveButton
import com.alezenonos.nestbaby.ui.Shown
import com.alezenonos.nestbaby.ui.ShownPhotos
import com.alezenonos.nestbaby.ui.theme.CardFill
import com.alezenonos.nestbaby.ui.theme.MemoryTint
import com.alezenonos.nestbaby.ui.theme.Muted
import com.alezenonos.nestbaby.ui.tint

/** Choosing which memories of [shown] to print, over the tabs. */
@Composable
internal fun PrintHost(
    shown: Shown,
    onBack: () -> Unit,
) {
    val today = shown.now.toLocalDate()
    var picks by rememberSaveable { mutableStateOf(PrintPicks()) }
    val printer = rememberMemoryPrinter(shown)
    var forStudio by rememberSaveable {
        // Files being made, or how that ended since the parent left, show first.
        mutableStateOf(shown.studio?.unseen == PrintKind.MEMORIES)
    }
    if (forStudio && shown.studio != null) {
        val chosen = shown.memories.toPrint(picks.ticked(shown.memories, today))
        StudioHost(shown, shown.studio, chosen, shown.asMemories()) { forStudio = false }
        return
    }
    val firstYear by firstYearOf(shown)
    var overYear by rememberSaveable { mutableStateOf(shown.studio?.unseen == PrintKind.FIRST_YEAR) }
    if (overYear) {
        FirstYearHost(shown, firstYear) { overYear = false }
        return
    }
    BackHandler(onBack = onBack)
    FullScreen {
        val ticked = picks.ticked(shown.memories, today)
        val actions =
            PrintActions(
                onBack = onBack,
                onChoice = { picks = picks.choose(it) },
                onToggle = { picks = picks.toggle(it.id, shown.memories, today) },
                onPrint = { printer?.print(shown.memories.toPrint(ticked)) },
                onStudio = { forStudio = true }.takeIf { shown.studio != null },
                firstYear = firstYear?.let { YearRow(firstYearTitle(shown.babyName)) { overYear = true } },
            )
        PrintScreen(shown.memories, shown.photos, Ticks(picks.choice, ticked), actions)
    }
    printer?.let { PrinterDialogs(it) }
}

/** What is chosen to print: the [choice], and the [ids] of the memories it ticks. */
internal class Ticks(
    val choice: PrintChoice,
    val ids: Set<String>,
)

/** The row that leads to the page of the first year, and its [title]. */
internal class YearRow(
    val title: String,
    val onOpen: () -> Unit,
)

/**
 * What the screen that chooses memories to print can do. Without [onStudio] it offers no files for a studio, and
 * without [firstYear] no page of the first year.
 */
internal class PrintActions(
    val onBack: () -> Unit,
    val onChoice: (PrintChoice) -> Unit,
    val onToggle: (Memory) -> Unit,
    val onPrint: () -> Unit,
    val onStudio: (() -> Unit)? = null,
    val firstYear: YearRow? = null,
)

/** The [memories], each with a box to tick, and one button that prints them. */
@Composable
internal fun PrintScreen(
    memories: List<Memory>,
    photos: ShownPhotos?,
    ticks: Ticks,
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
        actions.firstYear?.let { YearCard(it) }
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
            SaveButton(printLabel(ticks.ids.size), enabled = ticks.ids.isNotEmpty(), onClick = actions.onPrint)
            actions.onStudio?.let { onStudio ->
                TextButton(onStudio, Modifier.fillMaxWidth(), enabled = ticks.ids.isNotEmpty()) {
                    Text("Save for a print studio", fontSize = 16.sp)
                }
            }
        }
    }
}

@Composable
private fun YearCard(year: YearRow) =
    Card(
        onClick = year.onOpen,
        colors = CardDefaults.cardColors(containerColor = CardFill),
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconTile(R.drawable.ic_star, MemoryTint, 44.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(year.title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("One page: a photo and the numbers", fontSize = 13.sp, color = Muted)
            }
            Icon(painterResource(R.drawable.ic_chevron), contentDescription = null, tint = Muted)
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
