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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.logbook.BornEarly
import com.alezenonos.nestbaby.logbook.EARLY_CAVEAT
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.logbook.GrowthCurve
import com.alezenonos.nestbaby.logbook.GrowthMeasure
import com.alezenonos.nestbaby.logbook.GrowthTable
import com.alezenonos.nestbaby.logbook.Logbook
import com.alezenonos.nestbaby.logbook.Sex
import com.alezenonos.nestbaby.logbook.YOU
import com.alezenonos.nestbaby.logbook.beforeBirth
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.logbook.growth
import com.alezenonos.nestbaby.logbook.growthPoints
import com.alezenonos.nestbaby.logbook.latestGrowth
import com.alezenonos.nestbaby.ui.theme.HealthTint
import com.alezenonos.nestbaby.ui.theme.Muted
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Logs weight, length and head size, any of them on its own, and when they were taken. Save stays off until
 * one is filled in, every filled one reads as a number, and the day is not before the baby was [born].
 * With [initial] it edits that entry. Going back asks first when something was filled in or changed.
 */
@Composable
internal fun GrowthFormScreen(
    initial: Entry.Growth?,
    now: LocalDateTime,
    born: LocalDate,
    onBack: () -> Unit,
    onSave: (Entry.Growth) -> Unit,
) {
    var weight by rememberSaveable { mutableStateOf(initial.typed(GrowthMeasure.WEIGHT)) }
    var length by rememberSaveable { mutableStateOf(initial.typed(GrowthMeasure.LENGTH)) }
    var head by rememberSaveable { mutableStateOf(initial.typed(GrowthMeasure.HEAD)) }
    // Now, as it was when the form opened.
    val openedAt = rememberSaveable { initial?.at ?: now }
    var at by rememberSaveable { mutableStateOf(openedAt) }
    val grams = GrowthMeasure.WEIGHT.parse(weight)
    val lengthMm = GrowthMeasure.LENGTH.parse(length)
    val headMm = GrowthMeasure.HEAD.parse(head)
    val fields = listOf(weight to grams, length to lengthMm, head to headMm)
    val readable = fields.all { (typed, value) -> typed.isBlank() || value != null }
    val measured = listOfNotNull(grams, lengthMm, headMm).isNotEmpty()
    val canSave = readable && measured && beforeBirth(at, born) == null
    val changed = at != openedAt || GrowthMeasure.entries.map(initial::typed) != listOf(weight, length, head)
    FormScreen(
        if (initial == null) "Growth" else "Edit growth",
        onBack = askBeforeLeaving(changed, onBack),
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
        WhenRow(at, now, onChange = { at = it }, born = born)
    }
}

private fun Entry.Growth?.typed(measure: GrowthMeasure): String = this?.let(measure::of)?.let(measure::number).orEmpty()

@Composable
private fun MeasureField(
    measure: GrowthMeasure,
    typed: String,
    onTyped: (String) -> Unit,
) {
    val problem = measure.problem(typed)
    OutlinedTextField(
        value = typed,
        onValueChange = onTyped,
        label = { Text("${measure.label} (${measure.unit})") },
        singleLine = true,
        isError = problem != null,
        supportingText = { problem?.let { Text(it) } },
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

/**
 * The published curves behind the line: whose they are, for a baby born [early] or not, and what a parent's pick
 * does (null for a guest).
 */
internal class Curves(
    val sex: Sex? = null,
    early: BornEarly? = null,
    val onPick: ((Sex?) -> Unit)? = null,
) {
    /** Set only while it changes the curves. */
    val early = early?.takeIf { it.corrected }
}

/** The Growth screen over the tabs, for the baby in [shown]; the phone's back button closes it too. */
@Composable
internal fun GrowthHost(
    shown: Shown,
    actions: GrowthActions,
) {
    BackHandler(onBack = actions.onBack)
    var sample by rememberSaveable { mutableStateOf<Sex?>(null) }
    val family = shown.family
    val pick = { sex: Sex? -> shown.curves?.choose(sex) ?: run { sample = sex } }
    val sex = if (family == null) sample else family.view.sex
    val curves = Curves(sex, family?.view?.early, pick.takeUnless { shown.guest })
    FullScreen { GrowthScreen(shown.book, shown.born, actions, curves) }
}

/** Every measurement of the baby [born] then: one measure at a time as a line by age, and all as a list. */
@Composable
internal fun GrowthScreen(
    book: Logbook,
    born: LocalDate,
    actions: GrowthActions,
    curves: Curves = Curves(),
) {
    var measure by rememberSaveable { mutableStateOf(GrowthMeasure.WEIGHT) }
    FormScreen("Growth", actions.onBack, bottom = { SaveButton("Add a measurement", onClick = actions.onAdd) }) {
        Choices(GrowthMeasure.entries.map { it to it.label }, measure) { measure = it }
        val points = book.growthPoints(measure, born)
        if (points.isEmpty()) {
            Text("No ${measure.label.lowercase()} logged yet.", color = Muted, fontSize = 15.sp)
        } else {
            Card(modifier = Modifier.fillMaxWidth()) {
                val published = curves.sex?.let { publishedCurves(it, measure) }.orEmpty()
                val early = curves.early.takeIf { published.isNotEmpty() }
                if (early == null) {
                    GrowthChart(measure, points, published)
                } else {
                    GrowthChart(measure, points, published.map(early::curve), "Age in months from birth")
                }
            }
            CurvesSection(measure, curves)
        }
        SectionLabel("Measurements")
        book.growth().forEach { entry -> GrowthRow(entry) { actions.onOpen(entry.id) } }
    }
}

@Composable
private fun publishedCurves(
    sex: Sex,
    measure: GrowthMeasure,
): List<GrowthCurve> {
    val resources = LocalResources.current
    val table =
        remember {
            GrowthTable(resources.openRawResource(R.raw.growth_standard).bufferedReader().use { it.readText() })
        }
    return remember(sex, measure) { table.curves(sex, measure) }
}

/** Whose percentile curves to draw, for a parent to pick, and under drawn curves how to read them and their source. */
@Composable
private fun CurvesSection(
    measure: GrowthMeasure,
    curves: Curves,
) {
    curves.onPick?.let { onPick ->
        SectionLabel("Percentile curves")
        Choices(listOf<Pair<Sex?, String>>(null to "Off") + Sex.entries.map { it to it.label }, curves.sex, onPick)
    }
    if (curves.sex == null) return
    curves.early?.let { Text("${it.effect} $EARLY_CAVEAT", color = Muted, fontSize = 14.sp) }
    Text(
        "The grey lines are the 3rd, 15th, 50th, 85th and 97th percentiles. Of 100 healthy babies of the same age, " +
            "about 50 are below the 50 line and 3 below the 3 line.",
        color = Muted,
        fontSize = 14.sp,
    )
    Text("Source: ${measure.source}", color = Muted, fontSize = 13.sp)
}

/** How the publisher asks to be named: title, year and when the tables were read. */
private val GrowthMeasure.source: String
    get() {
        val table =
            when (this) {
                GrowthMeasure.WEIGHT -> "weight-for-age, 2006"
                GrowthMeasure.LENGTH -> "length/height-for-age, 2006"
                GrowthMeasure.HEAD -> "head circumference-for-age, 2007"
            }
        return "WHO, Child Growth Standards, $table. Read on 2026-12-21."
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
