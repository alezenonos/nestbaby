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
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.logbook.timeText
import com.alezenonos.nestbaby.ui.theme.Muted

/** The question Delete asks before removing an entry. */
internal const val DELETE_QUESTION = "Delete this entry? This removes it for everyone in the family."

/** What Edit and Delete do on an entry's or a memory's own screen. */
internal class EntryChange(
    val onEdit: () -> Unit,
    val onDelete: () -> Unit,
)

/**
 * One entry on its own: what, when, who logged and last changed it, with Edit and Delete. Without
 * [change] (a guest reading someone else's entry) it says why there are no buttons.
 */
@Composable
internal fun EntryScreen(
    entry: Entry,
    onBack: () -> Unit,
    change: EntryChange?,
    startAsking: Boolean = false,
) {
    var asking by rememberSaveable { mutableStateOf(startAsking) }
    FormScreen(
        entry.title,
        onBack,
        bottom = { change?.let { EditAndDelete(it.onEdit, onAskDelete = { asking = true }) } },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(entry.icon, entry.category.tint)
            Text(entry.detail, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionLabel("When")
            val day =
                entry.at.dayOfWeek.name
                    .take(DAY_LETTERS)
                    .lowercase()
                    .replaceFirstChar { it.uppercase() }
            Text("$day ${dateText(entry.at.toLocalDate())}, ${timeText(entry.at)}", fontSize = 16.sp)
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

private const val DAY_LETTERS = 3
