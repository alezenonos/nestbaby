package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.feeding.hasFood
import com.alezenonos.nestbaby.feeding.of
import com.alezenonos.nestbaby.feeding.with
import com.alezenonos.nestbaby.logbook.FoodMark
import com.alezenonos.nestbaby.logbook.REACTION_LIMIT
import com.alezenonos.nestbaby.logbook.Taste
import com.alezenonos.nestbaby.ui.family.NO_ADVICE
import com.alezenonos.nestbaby.ui.theme.Muted

/**
 * How each of the [picked] foods went down, one card each; none of it is needed. [before] are the foods logged
 * already.
 */
@Composable
internal fun FoodMarks(
    picked: List<String>,
    before: List<String>,
    marks: List<FoodMark>,
    onMarks: (List<FoodMark>) -> Unit,
) {
    if (picked.isEmpty()) return
    SectionLabel("How it went down (optional)")
    picked.forEach { food ->
        val first = remember(food, before) { !before.hasFood(food) }
        FoodMarkCard(marks.of(food), first) { onMarks(marks.with(it)) }
    }
    if (marks.any { it.reaction != null && picked.hasFood(it.food) }) {
        Text("Everyone in the family sees this in the log. $NO_ADVICE", color = Muted, fontSize = 13.sp)
    }
}

/** One food's [mark]: tapping what is picked takes it back. [first] says it was never logged before. */
@Composable
private fun FoodMarkCard(
    mark: FoodMark,
    first: Boolean,
    onMark: (FoodMark) -> Unit,
) = Card(modifier = Modifier.fillMaxWidth()) {
    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), Arrangement.spacedBy(4.dp)) {
        Text(if (first) "${mark.food} · first time logged" else mark.food, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Taste.entries.forEach { taste ->
                val on = mark.taste == taste
                MarkChip(taste.label, on) { onMark(mark.copy(taste = taste.takeUnless { on })) }
            }
            val reacted = mark.reaction != null
            MarkChip("Had a reaction", reacted) { onMark(mark.copy(reaction = "".takeUnless { reacted })) }
        }
        mark.reaction?.let { seen ->
            OutlinedTextField(
                value = seen,
                onValueChange = { onMark(mark.copy(reaction = it.take(REACTION_LIMIT))) },
                label = { Text("What you saw (optional)") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun MarkChip(
    label: String,
    on: Boolean,
    onTap: () -> Unit,
) = FilterChip(selected = on, onClick = onTap, label = { Text(label, fontSize = 15.sp) })
