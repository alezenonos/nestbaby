package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.logbook.CREAM_LIMIT
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.EntryStore
import com.alezenonos.nestbaby.logbook.HealthItem
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.allergies
import com.alezenonos.nestbaby.logbook.allergyLine
import com.alezenonos.nestbaby.logbook.creamNames
import com.alezenonos.nestbaby.logbook.justApplied
import com.alezenonos.nestbaby.logbook.momentText
import com.alezenonos.nestbaby.ui.theme.HealthTint
import com.alezenonos.nestbaby.ui.theme.Muted
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/**
 * The allergies the parents share, for a guest. With none it says to ask: the parents may not have written one
 * down, or may not share them, so it never says that the baby has no allergies. [syncedAt] says how old this is.
 */
@Composable
internal fun AllergiesCard(
    items: List<HealthItem>,
    syncedAt: LocalDateTime?,
    now: LocalDateTime,
) = Card(modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Allergies", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        val allergies = items.allergies()
        if (allergies.isEmpty()) Text("Nothing shared here. Ask the parents.", fontSize = 15.sp)
        allergies.forEach { allergy ->
            Column {
                Text(allergy.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                if (allergy.note.isNotBlank()) Text(allergy.note, fontSize = 15.sp)
            }
        }
        syncedAt?.let { Text("Up to date ${momentText(it, now)}", fontSize = 13.sp, color = Muted) }
    }
}

/**
 * A condition the baby has now, with its care note. With a cream it says when [last] it was put on, and
 * [onApplied] logs it now.
 */
@Composable
internal fun ConditionCareCard(
    item: HealthItem,
    last: Entry.Cream?,
    now: LocalDateTime,
    onApplied: () -> Unit,
) = Card(modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(if (item.cream.isBlank()) R.drawable.ic_medicine else R.drawable.ic_cream, HealthTint)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.name, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                if (item.care.isNotEmpty()) Text(item.care, fontSize = 15.sp)
                if (item.cream.isNotBlank()) {
                    val applied = last?.let { "Last applied ${momentText(it.at, now)} by ${byText(it.by)}" }
                    Text(applied ?: "Not applied yet", fontSize = 13.sp, color = Muted)
                }
            }
        }
        if (item.cream.isNotBlank()) {
            // Off for a minute after it is logged, so a second tap does not log it twice.
            Button(
                onClick = onApplied,
                enabled = !justApplied(last?.at, now),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Cream applied") }
        }
    }
}

/** The allergies at the top of a form that gives the baby something; nothing when this phone has none. */
@Composable
internal fun AllergyLine(items: List<HealthItem>) {
    items.allergyLine()?.let { Text(it, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
}

/** Changes a logged cream: its name and when it was put on. New ones are logged from Today's card. */
@Composable
internal fun CreamScreen(
    cream: Entry.Cream,
    shown: Shown,
    onBack: () -> Unit,
    onSave: (Entry.Cream) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(cream.name) }
    var at by rememberSaveable { mutableStateOf(cream.at) }
    val save = { onSave(cream.copy(at = at, name = name.trim())) }
    FormScreen("Edit cream", onBack, bottom = { SaveButton(enabled = name.isNotBlank(), onClick = save) }) {
        SectionLabel("Cream")
        NameField("Which cream", name, shown.book.creamNames()) { name = it.take(CREAM_LIMIT) }
        WhenRow(at, shown.now, onChange = { at = it })
    }
}

/**
 * This with what [logging] keeps up to date by itself: sync, the baby's growth curves and health profile as far
 * as this phone gets it, and when the phone last finished a sync.
 */
@Composable
internal fun Shown.following(logging: Logging?): Shown {
    val shown = copy(sync = logging?.sync?.collectAsState()?.value)
    val baby = logging?.parents?.baby ?: return shown
    val items by baby.health.items.collectAsState()
    val synced by baby.syncedAt.collectAsState()
    return shown.copy(curves = baby.curves, health = items, syncedAt = synced)
}

/**
 * Logs a cream, by its name, as put on [now], and offers Undo in the [snackbar] for a few seconds, in place of
 * the offer for the one before.
 */
@Composable
internal fun creamLogger(
    store: EntryStore,
    snackbar: SnackbarHostState,
    now: LocalDateTime,
): (String) -> Unit {
    val scope = rememberCoroutineScope()
    return { name ->
        val cream = Entry.Cream(now, YOU, name)
        store.add(cream)
        snackbar.currentSnackbarData?.dismiss()
        scope.launch {
            val answer = snackbar.showSnackbar("$name saved", actionLabel = "Undo", duration = SnackbarDuration.Long)
            if (answer == SnackbarResult.ActionPerformed) store.delete(cream.id)
        }
    }
}
