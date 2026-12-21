package com.alezenonos.nestbaby.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.GrowthMeasure
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.SampleBaby
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.logbook.growth
import com.alezenonos.nestbaby.logbook.growthPoints
import com.alezenonos.nestbaby.logbook.latestGrowth
import com.alezenonos.nestbaby.ui.theme.HealthTint
import com.alezenonos.nestbaby.ui.theme.Muted
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Logs weight, length and head size, any of them on its own, and the day they were taken. Save stays off
 * until one is filled in and every filled one reads as a number. With [initial] it edits that entry.
 */
@Composable
internal fun GrowthFormScreen(
    initial: Entry.Growth?,
    now: LocalDateTime,
    onBack: () -> Unit,
    onSave: (Entry.Growth) -> Unit,
) {
    var weight by rememberSaveable { mutableStateOf(initial.typed(GrowthMeasure.WEIGHT)) }
    var length by rememberSaveable { mutableStateOf(initial.typed(GrowthMeasure.LENGTH)) }
    var head by rememberSaveable { mutableStateOf(initial.typed(GrowthMeasure.HEAD)) }
    var at by rememberSaveable { mutableStateOf(initial?.at ?: now) }
    val grams = GrowthMeasure.WEIGHT.parse(weight)
    val lengthMm = GrowthMeasure.LENGTH.parse(length)
    val headMm = GrowthMeasure.HEAD.parse(head)
    val fields = listOf(weight to grams, length to lengthMm, head to headMm)
    val readable = fields.all { (typed, value) -> typed.isBlank() || value != null }
    val canSave = readable && listOfNotNull(grams, lengthMm, headMm).isNotEmpty()
    FormScreen(
        if (initial == null) "Growth" else "Edit growth",
        onBack,
        bottom = {
            SaveButton(enabled = canSave) {
                val entry = initial ?: Entry.Growth(at, YOU, grams, lengthMm, headMm)
                onSave(entry.copy(at = at, grams = grams, lengthMm = lengthMm, headMm = headMm))
            }
        },
    ) {
        Text("Fill in what you have. One is enough.", color = Muted, fontSize = 15.sp)
        MeasureField(GrowthMeasure.WEIGHT, weight) { weight = it }
        MeasureField(GrowthMeasure.LENGTH, length) { length = it }
        MeasureField(GrowthMeasure.HEAD, head) { head = it }
        WhenRow(at, now, onChange = { at = it }, pickDate = true)
    }
}

private fun Entry.Growth?.typed(measure: GrowthMeasure): String = this?.let(measure::of)?.let(measure::number).orEmpty()

@Composable
private fun MeasureField(
    measure: GrowthMeasure,
    typed: String,
    onTyped: (String) -> Unit,
) {
    val wrong = typed.isNotBlank() && measure.parse(typed) == null
    val (low, high) = measure.range.first to measure.range.last
    OutlinedTextField(
        value = typed,
        onValueChange = onTyped,
        label = { Text("${measure.label} (${measure.unit})") },
        singleLine = true,
        isError = wrong,
        supportingText = {
            if (wrong) Text("Enter ${measure.unit} from ${measure.number(low)} to ${measure.number(high)}")
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** What the Growth screen's taps do: go back, add a measurement or open one. */
internal class GrowthActions(
    val onBack: () -> Unit,
    val onAdd: () -> Unit,
    val onOpen: (id: String) -> Unit,
)

/** The Growth screen over the tabs, for the baby in [shown]; the phone's back button closes it too. */
@Composable
internal fun GrowthHost(
    shown: Shown,
    actions: GrowthActions,
) {
    BackHandler(onBack = actions.onBack)
    FullScreen { GrowthScreen(shown.book, shown.family?.view?.birthDate ?: SampleBaby.born, actions) }
}

/** Every measurement of the baby [born] then: one measure at a time as a line by age, and all as a list. */
@Composable
internal fun GrowthScreen(
    book: Logbook,
    born: LocalDate,
    actions: GrowthActions,
) {
    var measure by rememberSaveable { mutableStateOf(GrowthMeasure.WEIGHT) }
    FormScreen("Growth", actions.onBack, bottom = { SaveButton("Add a measurement", onClick = actions.onAdd) }) {
        Choices(GrowthMeasure.entries.map { it to it.label }, measure) { measure = it }
        val points = book.growthPoints(measure, born)
        if (points.isEmpty()) {
            Text("No ${measure.label.lowercase()} logged yet.", color = Muted, fontSize = 15.sp)
        } else {
            Card(modifier = Modifier.fillMaxWidth()) { GrowthChart(measure, points) }
        }
        SectionLabel("Measurements")
        book.growth().forEach { entry -> GrowthRow(entry) { actions.onOpen(entry.id) } }
    }
}

/** One set of measurements in the list: what was measured, on which day, and who logged it. */
@Composable
private fun GrowthRow(
    entry: Entry.Growth,
    onClick: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Open", onClick = onClick)) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(entry.detail, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(dateText(entry.at.toLocalDate()), fontSize = 13.sp, color = Muted)
            }
            ByBadge(entry.by)
        }
    }
}

/** Today's way to the Growth screen: the newest value of each measure. Nothing until one is logged. */
@Composable
internal fun GrowthCard(
    book: Logbook,
    onClick: () -> Unit,
) {
    val latest = book.latestGrowth() ?: return
    Card(modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Open", onClick = onClick)) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(R.drawable.ic_growth, HealthTint, size = 32.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Growth", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(latest, fontSize = 13.sp, color = Muted)
            }
            Icon(
                painterResource(R.drawable.ic_chevron),
                contentDescription = null,
                tint = Muted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
