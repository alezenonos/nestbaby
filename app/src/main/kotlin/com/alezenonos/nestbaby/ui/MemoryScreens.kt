package com.alezenonos.nestbaby.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.logbook.FestiveChoice
import com.alezenonos.nestbaby.logbook.FestiveTips
import com.alezenonos.nestbaby.logbook.MEMORY_NOTE_LIMIT
import com.alezenonos.nestbaby.logbook.MEMORY_TITLE_LIMIT
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.MemoryStore
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.ageAt
import com.alezenonos.nestbaby.logbook.authorLines
import com.alezenonos.nestbaby.logbook.before
import com.alezenonos.nestbaby.logbook.canSave
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.logbook.longDateText
import com.alezenonos.nestbaby.logbook.memoryIdeas
import com.alezenonos.nestbaby.logbook.tidied
import com.alezenonos.nestbaby.photos.PhotoDraft
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.ui.printing.PrinterDialogs
import com.alezenonos.nestbaby.ui.printing.rememberMemoryPrinter
import com.alezenonos.nestbaby.ui.theme.MemoryTint
import com.alezenonos.nestbaby.ui.theme.Muted
import java.time.LocalDate

/** The question Delete asks before removing a memory. */
internal const val DELETE_MEMORY_QUESTION = "Delete this memory? This removes it for everyone in the family."

/**
 * What the memory form goes by: [today], the [tips] that suggest a festive touch, and the [ideas] for a new
 * memory's title, a few at a time.
 */
internal data class MemoryHelp(
    val today: LocalDate,
    val tips: FestiveTips,
    val ideas: List<List<String>> = emptyList(),
)

/**
 * Writes a memory: a title, the date (today at first, and never later) and an optional note.
 * With [initial] it edits that memory. Save stays off until the memory can be saved. [photos] are its photos, and
 * [help] suggests a festive touch for its date and, while a new memory has no title, a few ideas for one.
 */
@Composable
internal fun MemoryFormScreen(
    initial: Memory?,
    help: MemoryHelp,
    onBack: () -> Unit,
    photos: @Composable () -> Unit = {},
    onSave: (Memory) -> Unit,
) {
    val today = help.today
    var title by rememberSaveable { mutableStateOf(initial?.title.orEmpty()) }
    var date by rememberSaveable { mutableStateOf(initial?.date ?: today) }
    var note by rememberSaveable { mutableStateOf(initial?.note.orEmpty()) }
    var festive by rememberSaveable { mutableStateOf(initial?.festive) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val memory = (initial ?: Memory(title, date, YOU)).copy(title = title, date = date, note = note, festive = festive)
    FormScreen(
        if (initial == null) "Memory" else "Edit memory",
        onBack,
        bottom = { SaveButton(enabled = memory.canSave(today)) { onSave(memory.tidied()) } },
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(MEMORY_TITLE_LIMIT) },
            label = { Text("Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (initial == null && title.isEmpty() && help.ideas.isNotEmpty()) {
            MemoryIdeas(help.ideas) { title = it }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionLabel("Date")
            OutlinedButton(onClick = { picking = true }) {
                Text(if (date == today) "Today" else dateText(date), fontSize = 16.sp)
            }
        }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(MEMORY_NOTE_LIMIT) },
            label = { Text("Note (optional)") },
            modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
        )
        photos()
        FestiveField(festive, help.tips.on(date)) { festive = it }
    }
    if (picking) {
        DateDialog(date, LocalDate.MIN..today, confirm = "Done", onDismiss = { picking = false }) {
            date = it
            picking = false
        }
    }
}

/** What stands around a memory on its page: when the baby was [born], and the memory [before] it with its [photo]. */
internal class MemoryAround(
    val born: LocalDate,
    val before: Memory? = null,
    val photo: (@Composable (Modifier) -> Unit)? = null,
)

/**
 * What a memory's page can do: go [onBack], open [onBefore], the memory before it, and [change] it. [onPrint] prints
 * it; null on a phone that cannot print.
 */
internal class MemoryActions(
    val onBack: () -> Unit,
    val change: EntryChange,
    val onPrint: (() -> Unit)? = null,
    val onBefore: () -> Unit = {},
)

/**
 * One memory on its own: its [photos] across the page, then its title, how old the baby was, the date, the note,
 * and who wrote and last changed it. Edit and Delete are in the bar above, never over a photo.
 */
@Composable
internal fun MemoryScreen(
    memory: Memory,
    around: MemoryAround,
    actions: MemoryActions,
    startAsking: Boolean = false,
    photos: @Composable () -> Unit = {},
) {
    var asking by rememberSaveable { mutableStateOf(startAsking) }
    Column(modifier = Modifier.fillMaxSize()) {
        MemoryBar(actions) { asking = true }
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            memory.festive?.let { FestiveBand(it, Modifier.fillMaxWidth().height(46.dp)) }
            photos()
            MemoryWords(memory, around.born)
        }
        around.before?.let { OneBefore(it, around.photo, actions.onBefore) }
    }
    if (asking) {
        ConfirmDelete(DELETE_MEMORY_QUESTION, onDismiss = { asking = false }) {
            asking = false
            actions.change.onDelete()
        }
    }
}

@Composable
private fun MemoryBar(
    actions: MemoryActions,
    onAskDelete: () -> Unit,
) {
    var more by remember { mutableStateOf(false) }
    Row(modifier = Modifier.height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = actions.onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back") }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = actions.change.onEdit) {
            Icon(painterResource(R.drawable.ic_edit), contentDescription = "Edit")
        }
        Box {
            IconButton(onClick = { more = true }) {
                Icon(painterResource(R.drawable.ic_more), contentDescription = "More")
            }
            DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                actions.onPrint?.let { onPrint ->
                    DropdownMenuItem(text = { Text("Print", fontSize = 16.sp) }, onClick = {
                        more = false
                        onPrint()
                    })
                }
                DropdownMenuItem(text = { Text("Delete", fontSize = 16.sp) }, onClick = {
                    more = false
                    onAskDelete()
                })
            }
        }
    }
}

@Composable
private fun MemoryWords(
    memory: Memory,
    born: LocalDate,
) {
    Column(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(memory.title, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
        ageAt(born, memory.date)?.let {
            val tint = memory.festive?.tint ?: MemoryTint
            Text(it, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = tint.foreground)
        }
        Text(longDateText(memory.date), fontSize = 15.sp, color = Muted)
        if (memory.note.isNotEmpty()) {
            Text(memory.note, fontSize = 17.sp, lineHeight = 24.sp, modifier = Modifier.padding(top = 8.dp))
        }
        Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            memory.authorLines().forEach { Text(it, fontSize = 14.sp, color = Muted) }
        }
    }
}

/** The memory before the one on show, with a small [photo] when it has one; a tap opens it. */
@Composable
private fun OneBefore(
    memory: Memory,
    photo: (@Composable (Modifier) -> Unit)?,
    onOpen: () -> Unit,
) {
    Card(modifier = Modifier.padding(14.dp).fillMaxWidth().clickable(onClickLabel = "Open", onClick = onOpen)) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val small = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))
            photo?.invoke(small) ?: IconTile(R.drawable.ic_star, memory.festive?.tint ?: MemoryTint, 52.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text("The one before", fontSize = 13.sp, color = Muted)
                Text(
                    memory.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(painterResource(R.drawable.ic_chevron), contentDescription = null, tint = Muted)
        }
    }
}

/**
 * An opened memory of [shown]: its own screen, one of its photos over the whole screen, or its form
 * while it is being edited. [onOpen] opens another memory by its id, and null goes back to the tabs.
 */
@Composable
internal fun MemoryHost(
    memory: Memory,
    shown: Shown,
    store: MemoryStore,
    onOpen: (String?) -> Unit,
) = key(memory.id) { OpenMemory(memory, shown, store, onOpen) }

@Composable
private fun OpenMemory(
    memory: Memory,
    shown: Shown,
    store: MemoryStore,
    onOpen: (String?) -> Unit,
) {
    val photos = shown.photos
    var editing by rememberSaveable { mutableStateOf(false) }
    // The memory as the edit began, so only what this parent changed is saved, kept across rotation so a
    // change the other parent synced meanwhile is not written over.
    var original by rememberSaveable { mutableStateOf<Memory?>(null) }
    // By its id, not its place: a photo that is deleted while it is open does not give its place to another.
    var viewing by rememberSaveable { mutableStateOf<String?>(null) }
    val added = photos?.of(memory.id).orEmpty()
    val viewed = added.indexOfFirst { it.id == viewing }
    if (photos != null && viewed >= 0) {
        BackHandler { viewing = null }
        PhotoViewer(added, viewed, photos.art) { viewing = null }
        return
    }
    FullScreen {
        if (editing) {
            BackHandler { editing = false }
            MemoryEditor(original ?: memory, memoryHelp(shown), photos, onBack = { editing = false }) { edited ->
                store.update(edited, by = YOU, original = original)
                editing = false
            }
        } else {
            BackHandler { onOpen(null) }
            val change =
                EntryChange(onEdit = {
                    original = memory
                    editing = true
                }, onDelete = {
                    store.delete(memory.id)
                    photos?.change(memory.id, PhotoDraft(removed = added.map { it.id }.toSet()))
                    onOpen(null)
                })
            val before = shown.memories.before(memory)
            val printer = rememberMemoryPrinter(shown)
            val onPrint = printer?.let { { it.print(listOf(memory)) } }
            val actions = MemoryActions({ onOpen(null) }, change, onPrint) { onOpen(before?.id) }
            MemoryScreen(memory, MemoryAround(shown.born, before, photos?.small(before)), actions) {
                photos?.let { PhotoColumn(added, it.art) { place -> viewing = added[place].id } }
            }
            printer?.let { PrinterDialogs(it) }
        }
    }
}

/** The first photo of [memory], small; null when it has none. */
private fun ShownPhotos.small(memory: Memory?): (@Composable (Modifier) -> Unit)? =
    of(memory?.id).firstOrNull()?.let { photo -> { art.saved(photo, PhotoSize.SMALL, it) } }

/** What the memory form goes by, with the season from the region this phone is set to and ideas from the album. */
@Composable
internal fun memoryHelp(shown: Shown): MemoryHelp {
    val country =
        LocalConfiguration.current.locales[0]
            .country
    val choice = shown.family?.view?.festive ?: FestiveChoice()
    val tips = FestiveTips(shown.born, country, choice)
    return MemoryHelp(shown.now.toLocalDate(), tips, memoryIdeas(shown.babyName, shown.memories))
}
