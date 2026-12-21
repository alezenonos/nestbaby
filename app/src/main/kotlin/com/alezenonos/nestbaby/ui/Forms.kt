package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.feeding.lastFormula
import com.alezenonos.nestbaby.logbook.Colour
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Milk
import com.alezenonos.nestbaby.logbook.NappyKind
import com.alezenonos.nestbaby.logbook.Side
import com.alezenonos.nestbaby.logbook.Texture
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.looking
import com.alezenonos.nestbaby.logbook.stepAmount
import com.alezenonos.nestbaby.logbook.timeText
import com.alezenonos.nestbaby.logbook.timerText
import com.alezenonos.nestbaby.ui.theme.Muted
import java.time.Duration
import java.time.LocalDateTime

private const val DEFAULT_BOTTLE_ML = 70

/** Who "you" are until sign-in exists: the parent holding this phone. */
private val quickAmounts = listOf(60, 90, 120)

/** A full screen form: back arrow and title, the fields, and a Save button at the bottom. */
@Composable
internal fun FormScreen(
    title: String,
    onBack: () -> Unit,
    bottom: @Composable () -> Unit,
    fields: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.height(64.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back") }
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        }
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) { fields() }
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { bottom() }
    }
}

@Composable
internal fun SaveButton(
    label: String = "Save",
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun <T> Choices(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    // Scrolls sideways rather than squeeze a label onto two lines on a narrow phone.
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(label, fontSize = 15.sp, maxLines = 1, softWrap = false) },
            )
        }
    }
}

/** [Choices] a parent may skip: nothing is picked at first, and tapping the picked one clears it. */
@Composable
internal fun <T : Any> OptionalChoices(
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T?) -> Unit,
) = Choices(options, selected) { tapped -> onSelect(tapped.takeIf { it != selected }) }

internal fun String.capitalised() = replaceFirstChar { it.uppercase() }

/** A big value between − and + buttons, as on the bottle form. */
@Composable
internal fun Stepper(
    value: String,
    onStep: (up: Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        FilledTonalIconButton(onClick = { onStep(false) }, modifier = Modifier.size(56.dp)) {
            Text("−", fontSize = 26.sp)
        }
        Text(
            value,
            fontSize = 34.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        FilledTonalIconButton(onClick = { onStep(true) }, modifier = Modifier.size(56.dp)) {
            Text("+", fontSize = 26.sp)
        }
    }
}

/** Names typed before, as chips that fill the name in; nothing shows when there are none. */
@Composable
internal fun NameField(
    label: String,
    name: String,
    usedNames: List<String>,
    onName: (String) -> Unit,
) {
    if (usedNames.isNotEmpty()) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            usedNames.forEach { used ->
                FilterChip(selected = used == name, onClick = { onName(used) }, label = { Text(used) })
            }
        }
    }
    OutlinedTextField(
        value = name,
        onValueChange = onName,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * Logs a bottle: milk, for formula its brand and variation, amount with a stepper and quick picks, when,
 * and an optional note. A new bottle starts on the last formula logged in [book]. With [initial] it edits
 * that bottle instead, keeping its id and author.
 */
@Composable
internal fun BottleScreen(
    initial: Entry.Bottle?,
    now: LocalDateTime,
    book: Logbook,
    onBack: () -> Unit,
    onSave: (Entry.Bottle) -> Unit,
) {
    var milk by rememberSaveable { mutableStateOf(initial?.milk ?: Milk.FORMULA) }
    val last = if (initial == null) book.lastFormula() else null
    var brand by rememberSaveable { mutableStateOf(initial?.brand ?: last?.first.orEmpty()) }
    var variation by rememberSaveable { mutableStateOf(initial?.variation ?: last?.second.orEmpty()) }
    var amount by rememberSaveable { mutableIntStateOf(initial?.millilitres ?: DEFAULT_BOTTLE_ML) }
    var note by rememberSaveable { mutableStateOf(initial?.note.orEmpty()) }
    var at by rememberSaveable { mutableStateOf(initial?.at ?: now) }
    val save = {
        val bottle = initial ?: Entry.Bottle(at, YOU, amount, milk)
        val formula = milk == Milk.FORMULA
        onSave(
            bottle.copy(
                at = at,
                millilitres = amount,
                milk = milk,
                note = note,
                brand = if (formula) brand.trim() else "",
                variation = if (formula && brand.isNotBlank()) variation.trim() else "",
            ),
        )
    }
    val title = if (initial == null) "Bottle" else "Edit bottle"
    FormScreen(title, onBack, bottom = { SaveButton(enabled = amount > 0, onClick = save) }) {
        SectionLabel("Milk")
        Choices(Milk.entries.map { it to it.label }, milk) { milk = it }
        if (milk == Milk.FORMULA) {
            FormulaPicker(brand, variation, book) { pickedBrand, pickedVariation ->
                brand = pickedBrand
                variation = pickedVariation
            }
        }
        SectionLabel("Amount")
        Stepper("$amount ml") { up -> amount = stepAmount(amount, up) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            quickAmounts.forEach { ml -> OutlinedButton(onClick = { amount = ml }) { Text("$ml ml") } }
        }
        WhenRow(at, now, onChange = { at = it })
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note (optional)") },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Logs a nappy in as few as three taps: open, pick, save. A dirty one also offers its texture and colour,
 * which can be skipped. With [initial] it edits that nappy.
 */
@Composable
internal fun NappyScreen(
    initial: Entry.Nappy?,
    now: LocalDateTime,
    onBack: () -> Unit,
    onSave: (Entry.Nappy) -> Unit,
) {
    var kind by rememberSaveable { mutableStateOf(initial?.kind) }
    var texture by rememberSaveable { mutableStateOf(initial?.texture) }
    var colour by rememberSaveable { mutableStateOf(initial?.colour) }
    var rash by rememberSaveable { mutableStateOf(initial?.rash ?: false) }
    var note by rememberSaveable { mutableStateOf(initial?.note.orEmpty()) }
    var at by rememberSaveable { mutableStateOf(initial?.at ?: now) }
    val save = { picked: NappyKind ->
        val nappy = initial ?: Entry.Nappy(at, YOU, picked, rash)
        onSave(nappy.copy(at = at, kind = picked, rash = rash, note = note).looking(texture, colour))
    }
    FormScreen(
        if (initial == null) "Nappy" else "Edit nappy",
        onBack,
        bottom = { SaveButton(enabled = kind != null) { kind?.let(save) } },
    ) {
        SectionLabel("What was in it")
        Choices(NappyKind.entries.map { it to it.shortLabel }, kind) { kind = it }
        if (kind?.isDirty == true) {
            SectionLabel("Texture (optional)")
            OptionalChoices(Texture.entries.map { it to it.label.capitalised() }, texture) { texture = it }
            SectionLabel("Colour (optional)")
            OptionalChoices(Colour.entries.map { it to it.label.capitalised() }, colour) { colour = it }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Nappy rash", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Switch(checked = rash, onCheckedChange = { rash = it })
        }
        WhenRow(at, now, onChange = { at = it })
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note (optional)") },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private val NappyKind.shortLabel
    get() = if (this == NappyKind.BOTH) "Both" else label.capitalised()

/** A breastfeed side being timed ([side]), and when the feed it belongs to [began]: its first side's start. */
internal data class OpenFeed(
    val side: Entry.Breastfeed,
    val began: LocalDateTime,
)

/**
 * Times a breastfeed: [open] is the side open now, or null before it starts; the clock counts from the start
 * of the feed's first side. [onSide] starts the timer or switches side; [onFinish] stops it, saving or
 * discarding the open side.
 */
@Composable
internal fun FeedTimerScreen(
    now: LocalDateTime,
    open: OpenFeed?,
    onBack: () -> Unit,
    onSide: (Side) -> Unit,
    onFinish: (save: Boolean) -> Unit,
) {
    FormScreen(
        "Breastfeed",
        onBack,
        bottom = {
            if (open == null) {
                SaveButton("Start on the left") { onSide(Side.LEFT) }
                OutlinedButton(
                    onClick = { onSide(Side.RIGHT) },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("Start on the right", fontSize = 16.sp)
                }
            } else {
                SaveButton("Stop and save") { onFinish(true) }
                OutlinedButton(
                    onClick = { onFinish(false) },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("Discard", fontSize = 16.sp)
                }
            }
        },
    ) {
        val seconds = open?.let { Duration.between(it.began, now).seconds } ?: 0
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(timerText(seconds), fontSize = 64.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                open?.let { "Started ${timeText(it.began)} by ${byText(it.side.by)}" } ?: "Not started",
                color = Muted,
                fontSize = 15.sp,
            )
        }
        if (open != null) {
            SectionLabel("Side")
            Choices(
                Side.entries.map { it to it.label.replaceFirstChar { c -> c.uppercase() } },
                open.side.side,
                onSide,
            )
        }
        Text(
            "The timer keeps running when the app is closed, and the other parent sees it.",
            color = Muted,
            fontSize = 13.sp,
        )
    }
}

/** Who did something, as the middle of a sentence: "you" for this parent, otherwise their name. */
internal fun byText(by: String): String = if (by == YOU) "you" else by
