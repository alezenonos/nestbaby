package com.alezenonos.nestbaby.ui.family

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.logbook.BornEarly
import com.alezenonos.nestbaby.logbook.CREAM_LIMIT
import com.alezenonos.nestbaby.logbook.CREAM_WHEN_LIMIT
import com.alezenonos.nestbaby.logbook.HEALTH_NAME_LIMIT
import com.alezenonos.nestbaby.logbook.HEALTH_NOTE_LIMIT
import com.alezenonos.nestbaby.logbook.HealthItem
import com.alezenonos.nestbaby.logbook.HealthKind
import com.alezenonos.nestbaby.logbook.HealthProfile
import com.alezenonos.nestbaby.logbook.allergies
import com.alezenonos.nestbaby.logbook.allergiesShared
import com.alezenonos.nestbaby.logbook.allergySharing
import com.alezenonos.nestbaby.logbook.currentConditions
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.logbook.pastConditions
import com.alezenonos.nestbaby.logbook.tidied
import com.alezenonos.nestbaby.ui.BabyTools
import com.alezenonos.nestbaby.ui.Card
import com.alezenonos.nestbaby.ui.ConfirmDelete
import com.alezenonos.nestbaby.ui.FormScreen
import com.alezenonos.nestbaby.ui.NameField
import com.alezenonos.nestbaby.ui.ParentTools
import com.alezenonos.nestbaby.ui.SaveButton
import com.alezenonos.nestbaby.ui.SectionLabel
import com.alezenonos.nestbaby.ui.Setting
import com.alezenonos.nestbaby.ui.SwitchRow
import com.alezenonos.nestbaby.ui.theme.Muted
import java.time.LocalDate

private val COMMON_ALLERGIES =
    listOf("Egg", "Cow's milk", "Peanut", "Tree nuts", "Fish", "Wheat", "Sesame", "Penicillin")
private val COMMON_CONDITIONS = listOf("Nappy rash", "Dry skin", "Eczema", "Reflux")

internal const val DELETE_HEALTH_QUESTION = "Delete this? This removes it for everyone in the family."
internal const val NO_ADVICE = "NestBaby gives no medical advice."

/** The baby's allergies and conditions, as far as this phone has them. */
@Composable
internal fun healthItems(tools: ParentTools?): List<HealthItem> =
    tools
        ?.baby
        ?.health
        ?.items
        ?.collectAsState()
        ?.value
        .orEmpty()

/** What a parent can do on the health profile: open an item or the due date, add one, or change what guests see. */
internal class HealthActions(
    val onAdd: (HealthKind) -> Unit = {},
    val onOpen: (HealthItem) -> Unit = {},
    val onShareAllergies: (Boolean) -> Unit = {},
    val onEarly: () -> Unit = {},
    /** Saves the item as it now is, over the one on show. */
    val onChange: (changed: HealthItem, original: HealthItem) -> Unit = { _, _ -> },
)

/** The health profile of [view]'s baby, for the parents: the list, and the form for one thing on it over it. */
@Composable
internal fun HealthHost(
    tools: BabyTools,
    view: FamilyView,
    onBack: () -> Unit,
) {
    var early by rememberSaveable { mutableStateOf(false) }
    if (early) {
        BackHandler { early = false }
        BornEarlyScreen(view.birthDate, view.early?.due, onBack = { early = false }) {
            tools.due.choose(it)
            early = false
        }
    } else {
        ItemsHost(tools.health, tools.correction.today(), view.early, onBack) { early = true }
    }
}

@Composable
private fun ItemsHost(
    profile: HealthProfile,
    today: LocalDate,
    early: BornEarly?,
    onBack: () -> Unit,
    onEarly: () -> Unit,
) {
    val items by profile.items.collectAsState()
    var adding by rememberSaveable { mutableStateOf<HealthKind?>(null) }
    // As it was when the form opened, so only what this parent changed is saved.
    var editing by rememberSaveable { mutableStateOf<HealthItem?>(null) }
    val close = {
        adding = null
        editing = null
    }
    // A new allergy is shared like the others; a new condition only once a parent says so.
    val shared = adding == HealthKind.ALLERGY && items.allergiesShared()
    val item = editing ?: adding?.let { HealthItem(it, "", shared = shared) }
    if (item == null) {
        BackHandler(onBack = onBack)
        val actions =
            HealthActions({ adding = it }, { editing = it }, profile::shareAllergies, onEarly, profile::update)
        HealthProfileScreen(items, today, early, onBack, actions)
        return
    }
    BackHandler(onBack = close)
    val delete = {
        profile.delete(item.id)
        close()
    }
    HealthItemScreen(item, onBack = close, onDelete = delete.takeIf { editing != null }) { saved ->
        editing?.let { profile.update(saved, it) } ?: profile.add(saved)
        close()
    }
}

/** The baby's allergies, conditions and due date, each opening its form, with what guests see of them. */
@Composable
internal fun HealthProfileScreen(
    items: List<HealthItem>,
    today: LocalDate,
    early: BornEarly?,
    onBack: () -> Unit,
    actions: HealthActions,
) = FormScreen("Health profile", onBack, bottom = {}) {
    if (items.isEmpty()) Text("Nothing here is required. Add only what helps.", color = Muted, fontSize = 15.sp)
    SectionLabel("Allergies")
    val allergies = items.allergies()
    Card(modifier = Modifier.fillMaxWidth()) {
        Column {
            allergies.forEach { Setting(it.name, it.note, onClick = { actions.onOpen(it) }) }
            Setting("Add an allergy", "", onClick = { actions.onAdd(HealthKind.ALLERGY) })
            if (allergies.isNotEmpty()) {
                val shared = items.allergiesShared()
                SwitchRow("Guests see allergies", items.allergySharing(), shared, actions.onShareAllergies)
            }
        }
    }
    if (allergies.isEmpty()) {
        val text = "Guests will see allergies. Once you add one, you can turn that off here."
        Text(text, color = Muted, fontSize = 13.sp)
    }
    SectionLabel("Current conditions")
    items.currentConditions().forEach { ConditionCard(it, today, actions) }
    Card(modifier = Modifier.fillMaxWidth()) {
        val detail = "Such as dry skin or nappy rash. Only parents see it until you share it."
        Setting("Add a condition", detail, onClick = { actions.onAdd(HealthKind.CONDITION) })
    }
    PastConditions(items.pastConditions(), actions.onOpen)
    SectionLabel("Born early")
    Card(modifier = Modifier.fillMaxWidth()) {
        if (early == null) {
            val detail = "For a baby born before 37 weeks. The growth curves then count from the due date."
            Setting("Add the due date", detail, onClick = actions.onEarly)
        } else {
            Setting("Due ${dateText(early.due)}", early.problem ?: "Born ${early.text}", onClick = actions.onEarly)
        }
    }
}

@Composable
private fun PastConditions(
    past: List<HealthItem>,
    onOpen: (HealthItem) -> Unit,
) {
    if (past.isNotEmpty()) {
        SectionLabel("Past, only parents see these")
        Card(modifier = Modifier.fillMaxWidth()) {
            Column {
                past.forEach { item ->
                    val better = item.endedOn?.let { "Better on ${dateText(it)}" }.orEmpty()
                    Setting(item.name, better, onClick = { onOpen(item) })
                }
            }
        }
    }
}

/** A condition the baby has now: its care note, whether guests see it, and a tap for when it is better. */
@Composable
private fun ConditionCard(
    item: HealthItem,
    today: LocalDate,
    actions: HealthActions,
) = Card(modifier = Modifier.fillMaxWidth()) {
    Column {
        Setting(item.name, item.care, onClick = { actions.onOpen(item) })
        SharedSwitch(item.shared) { actions.onChange(item.copy(shared = it), item) }
        TextButton(
            onClick = { actions.onChange(item.copy(endedOn = today), item) },
            modifier = Modifier.padding(start = 4.dp),
        ) { Text("Better now") }
    }
}

@Composable
private fun SharedSwitch(
    shared: Boolean,
    onShare: (Boolean) -> Unit,
) {
    val detail = if (shared) "They see its name and care note" else "Only parents see it here"
    SwitchRow("Guests see this one", detail, shared, onShare)
}

/**
 * Writes [item], an allergy or a condition: a new one, or with [onDelete] one that is there already. Save
 * stays off until it has a name.
 */
@Composable
internal fun HealthItemScreen(
    item: HealthItem,
    onBack: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: (HealthItem) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(item.name) }
    var note by rememberSaveable { mutableStateOf(item.note) }
    var cream by rememberSaveable { mutableStateOf(item.cream) }
    var creamWhen by rememberSaveable { mutableStateOf(item.creamWhen) }
    var shared by rememberSaveable { mutableStateOf(item.shared) }
    var asking by rememberSaveable { mutableStateOf(false) }
    val written = item.copy(name = name, note = note, cream = cream, creamWhen = creamWhen, shared = shared).tidied()
    val allergy = item.kind == HealthKind.ALLERGY
    val what = if (allergy) "allergy" else "condition"
    FormScreen(
        if (onDelete == null) "Add ${if (allergy) "an" else "a"} $what" else "Edit $what",
        onBack,
        bottom = {
            SaveButton(enabled = written.canSave) { onSave(written) }
            if (item.endedOn != null) {
                TextButton(
                    onClick = { onSave(written.copy(endedOn = null)) },
                    enabled = written.canSave,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("The baby has this again") }
            }
            if (onDelete != null) {
                TextButton(onClick = { asking = true }, modifier = Modifier.fillMaxWidth()) { Text("Delete") }
            }
        },
    ) {
        if (allergy) {
            NameField("Allergy", name, COMMON_ALLERGIES) { name = it.take(HEALTH_NAME_LIMIT) }
            NoteField(note) { note = it }
            val readers = if (shared) "Guests read exactly what you write here." else "Only parents see this."
            Text("$readers $NO_ADVICE", color = Muted, fontSize = 13.sp)
        } else {
            NameField("Condition", name, COMMON_CONDITIONS) { name = it.take(HEALTH_NAME_LIMIT) }
            SectionLabel("Care note (optional)")
            CareFields(cream, creamWhen, { cream = it }, { creamWhen = it })
            Card(modifier = Modifier.fillMaxWidth()) { SharedSwitch(shared) { shared = it } }
            val log = "Medicines, creams and nappies in the log stay visible to guests."
            Text("Off means only parents see it here. $log $NO_ADVICE", color = Muted, fontSize = 13.sp)
        }
    }
    if (asking && onDelete != null) ConfirmDelete(DELETE_HEALTH_QUESTION, { asking = false }, onDelete)
}

@Composable
private fun NoteField(
    note: String,
    onNote: (String) -> Unit,
) = OutlinedTextField(
    value = note,
    onValueChange = { onNote(it.take(HEALTH_NOTE_LIMIT)) },
    label = { Text("What should someone do? (optional)") },
    modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
)

/** Which cream a condition needs, and when. */
@Composable
private fun CareFields(
    cream: String,
    creamWhen: String,
    onCream: (String) -> Unit,
    onWhen: (String) -> Unit,
) {
    OutlinedTextField(
        value = cream,
        onValueChange = { onCream(it.take(CREAM_LIMIT)) },
        label = { Text("Which cream") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = creamWhen,
        onValueChange = { onWhen(it.take(CREAM_WHEN_LIMIT)) },
        label = { Text("When, such as at every nappy change") },
        modifier = Modifier.fillMaxWidth(),
    )
}
