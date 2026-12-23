package com.alezenonos.nestbaby.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.logbook.MEMORY_NOTE_LIMIT
import com.alezenonos.nestbaby.logbook.MEMORY_TITLE_LIMIT
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.logbook.MemoryStore
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.authorLines
import com.alezenonos.nestbaby.logbook.canSave
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.logbook.tidied
import com.alezenonos.nestbaby.photos.PhotoDraft
import com.alezenonos.nestbaby.ui.theme.MemoryTint
import com.alezenonos.nestbaby.ui.theme.Muted
import java.time.LocalDate

/** The question Delete asks before removing a memory. */
internal const val DELETE_MEMORY_QUESTION = "Delete this memory? This removes it for everyone in the family."

/**
 * Writes a memory: a title, the date (today at first, never later than [today]) and an optional note.
 * With [initial] it edits that memory. Save stays off until the memory can be saved. [photos] are its photos.
 */
@Composable
internal fun MemoryFormScreen(
    initial: Memory?,
    today: LocalDate,
    onBack: () -> Unit,
    photos: @Composable () -> Unit = {},
    onSave: (Memory) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(initial?.title.orEmpty()) }
    var date by rememberSaveable { mutableStateOf(initial?.date ?: today) }
    var note by rememberSaveable { mutableStateOf(initial?.note.orEmpty()) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val memory = (initial ?: Memory(title, date, YOU)).copy(title = title, date = date, note = note)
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
    }
    if (picking) {
        DateDialog(date, LocalDate.MIN..today, confirm = "Done", onDismiss = { picking = false }) {
            date = it
            picking = false
        }
    }
}

/** One memory on its own: title, date, note, [photos], who wrote and last changed it, with Edit and Delete. */
@Composable
internal fun MemoryScreen(
    memory: Memory,
    onBack: () -> Unit,
    change: EntryChange,
    startAsking: Boolean = false,
    photos: @Composable () -> Unit = {},
) {
    var asking by rememberSaveable { mutableStateOf(startAsking) }
    FormScreen(
        "Memory",
        onBack,
        bottom = { EditAndDelete(change.onEdit, onAskDelete = { asking = true }) },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(R.drawable.ic_star, MemoryTint)
            Column {
                Text(memory.title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(dateText(memory.date), fontSize = 14.sp, color = Muted)
            }
        }
        if (memory.note.isNotEmpty()) Text(memory.note, fontSize = 16.sp, lineHeight = 22.sp)
        photos()
        Column(modifier = Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            memory.authorLines().forEach { Text(it, fontSize = 15.sp, color = Muted) }
        }
    }
    if (asking) {
        ConfirmDelete(DELETE_MEMORY_QUESTION, onDismiss = { asking = false }) {
            asking = false
            change.onDelete()
        }
    }
}

/**
 * An opened memory with its [photos]: its own screen, one of its photos over the whole screen, or its form
 * while it is being edited. [onClose] goes back to the tabs.
 */
@Composable
internal fun MemoryHost(
    memory: Memory,
    today: LocalDate,
    store: MemoryStore,
    photos: ShownPhotos?,
    onClose: () -> Unit,
) {
    var editing by rememberSaveable(memory.id) { mutableStateOf(false) }
    // The memory as the edit began, so only what this parent changed is saved, kept across rotation so a
    // change the other parent synced meanwhile is not written over.
    var original by rememberSaveable(memory.id) { mutableStateOf<Memory?>(null) }
    // By its id, not its place: a photo that is deleted while it is open does not give its place to another.
    var viewing by rememberSaveable(memory.id) { mutableStateOf<String?>(null) }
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
            MemoryEditor(original ?: memory, today, photos, onBack = { editing = false }) { edited ->
                store.update(edited, by = YOU, original = original)
                editing = false
            }
        } else {
            BackHandler(onBack = onClose)
            val change =
                EntryChange(onEdit = {
                    original = memory
                    editing = true
                }, onDelete = {
                    store.delete(memory.id)
                    photos?.change(memory.id, PhotoDraft(removed = added.map { it.id }.toSet()))
                    onClose()
                })
            MemoryScreen(memory, onBack = onClose, change = change) {
                photos?.let { PhotoColumn(added, it.art) { place -> viewing = added[place].id } }
            }
        }
    }
}
