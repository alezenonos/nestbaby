package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.authorLines
import com.alezenonos.nestbaby.ui.theme.Muted

/** The question Delete asks before removing an entry. */
internal const val DELETE_QUESTION = "Delete this entry? This removes it for everyone in the family."

/** The question asked before removing only a nappy's photo. */
internal const val DELETE_PHOTO_QUESTION = "Delete this photo? The nappy stays in the log."

/** What Edit and Delete do on an entry's or a memory's own screen. */
internal class EntryChange(
    val onEdit: () -> Unit,
    val onDelete: () -> Unit,
)

/** A nappy's photo on its own screen: what [shows] it, and what deleting it alone does. */
internal class EntryPhoto(
    val shows: @Composable () -> Unit,
    val onDelete: () -> Unit,
)

/**
 * One entry on its own: what, when, who logged and last changed it, with Edit and Delete. Without
 * [change] (a guest reading someone else's entry) it says why there are no buttons. [photo] is a nappy's.
 */
@Composable
internal fun EntryScreen(
    entry: Entry,
    onBack: () -> Unit,
    change: EntryChange?,
    startAsking: Boolean = false,
    photo: EntryPhoto? = null,
) {
    var asking by rememberSaveable { mutableStateOf(startAsking) }
    var askingPhoto by rememberSaveable { mutableStateOf(false) }
    FormScreen(
        entry.title,
        onBack,
        bottom = {
            change?.let { EditAndDelete(it.onEdit, onAskDelete = { asking = true }) }
            if (photo != null) {
                TextButton(onClick = { askingPhoto = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Delete the photo only", fontSize = 16.sp)
                }
            }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(entry.icon, entry.category.tint)
            Text(entry.detail, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        photo?.shows?.invoke()
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionLabel("When")
            Text(whenText(entry), fontSize = 16.sp)
        }
        if (entry is Entry.Solids && entry.marks.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionLabel("How it went down")
                entry.marks.forEach { Text("${it.food}: ${it.text}", fontSize = 16.sp) }
            }
        }
        Column(modifier = Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            entry.authorLines().forEach { Text(it, fontSize = 15.sp, color = Muted) }
            if (change == null) Text("As a guest you can change only what you logged.", fontSize = 15.sp, color = Muted)
        }
    }
    if (asking && change != null) {
        ConfirmDelete(DELETE_QUESTION, onDismiss = { asking = false }) {
            asking = false
            change.onDelete()
        }
    }
    if (askingPhoto && photo != null) {
        ConfirmDelete(DELETE_PHOTO_QUESTION, onDismiss = { askingPhoto = false }) {
            askingPhoto = false
            photo.onDelete()
        }
    }
}

/** Asks [question] once before deleting: Delete runs [onDelete], Cancel or tapping outside [onDismiss]. */
@Composable
internal fun ConfirmDelete(
    question: String,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(question, fontSize = 16.sp) },
        confirmButton = { TextButton(onClick = onDelete) { Text("Delete") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** The Edit and Delete buttons at the bottom of an entry's or a memory's own screen. */
@Composable
internal fun EditAndDelete(
    onEdit: () -> Unit,
    onAskDelete: () -> Unit,
) {
    SaveButton("Edit", onClick = onEdit)
    OutlinedButton(
        onClick = onAskDelete,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Text("Delete", fontSize = 16.sp)
    }
}
