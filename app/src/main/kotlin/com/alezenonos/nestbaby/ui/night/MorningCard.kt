package com.alezenonos.nestbaby.ui.night

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.night.Effort
import com.alezenonos.nestbaby.night.NightPlan
import com.alezenonos.nestbaby.night.PlanAsk
import com.alezenonos.nestbaby.night.RatedNight
import com.alezenonos.nestbaby.night.weekOf
import com.alezenonos.nestbaby.night.weekText
import com.alezenonos.nestbaby.ui.Card
import com.alezenonos.nestbaby.ui.theme.FeedTint
import com.alezenonos.nestbaby.ui.theme.Line
import com.alezenonos.nestbaby.ui.theme.MemoryTint
import com.alezenonos.nestbaby.ui.theme.Muted
import com.alezenonos.nestbaby.ui.theme.tealButton
import java.time.LocalDate

private const val NO_ANSWER = 0.06f

/** Asks how the night that began on [night] was, over the week's [answers]. */
@Composable
internal fun MorningCard(
    night: LocalDate,
    answers: Map<LocalDate, Effort>,
    onRate: (Effort) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("How was the night?", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Effort.entries.forEach { effort ->
                    Option(answers[night] == effort, { onRate(effort) }) {
                        Text(
                            effort.label,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                        )
                    }
                }
            }
            Week(weekOf(night, answers))
        }
    }
}

/** Asks [ask] about the night plan; [onPlan] keeps the plan the answer leaves. */
@Composable
internal fun PlanCard(
    ask: PlanAsk,
    onPlan: (NightPlan) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(ask.question, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text(ask.detail)
            Button(
                onClick = { onPlan(ask.yes.plan) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = tealButton(),
            ) {
                Text(ask.yes.label, fontSize = 16.sp)
            }
            TextButton(onClick = { onPlan(ask.no.plan) }, modifier = Modifier.fillMaxWidth()) {
                Text(ask.no.label, fontSize = 16.sp)
            }
        }
    }
}

/** The nights as bars, lower for easier; last night's stands out. */
@Composable
private fun Week(week: List<RatedNight>) {
    Column(
        modifier = Modifier.clearAndSetSemantics { contentDescription = weekText(week) },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Last 7 nights", color = Muted, fontSize = 13.sp)
        Row(
            modifier = Modifier.height(64.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            week.forEachIndexed { place, rated ->
                val color =
                    when {
                        rated.effort == null -> Line
                        place == week.lastIndex -> FeedTint.strong
                        else -> MemoryTint.strong
                    }
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(rated.effort?.bar ?: NO_ANSWER)
                            .background(color, RoundedCornerShape(6.dp)),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(week.first().day, color = Muted, fontSize = 13.sp)
            Text("Last night", color = Muted, fontSize = 13.sp)
        }
    }
}
