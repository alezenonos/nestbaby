package com.alezenonos.nestbaby.ui.look

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.look.ScreenChoice
import com.alezenonos.nestbaby.look.ScreenSettings
import com.alezenonos.nestbaby.reminders.stepTime
import com.alezenonos.nestbaby.ui.Card
import com.alezenonos.nestbaby.ui.FormScreen
import com.alezenonos.nestbaby.ui.reminders.StepRow
import com.alezenonos.nestbaby.ui.theme.Muted

/** Picks when this phone's screens are dark; the hours show only while "Dark at night" is picked. */
@Composable
internal fun ScreenScreen(
    settings: ScreenSettings,
    onBack: () -> Unit,
    onChange: (ScreenSettings) -> Unit,
) {
    FormScreen(title = "Screen", onBack = onBack, bottom = {}) {
        Text(
            "A dark screen is dimmer and warmer, for feeds at night. This is for this phone only.",
            color = Muted,
            fontSize = 14.sp,
        )
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.selectableGroup()) {
                ScreenChoice.entries.forEach { choice ->
                    ChoiceRow(choice.label, choice == settings.choice) { onChange(settings.copy(choice = choice)) }
                }
                if (settings.choice == ScreenChoice.NIGHT) {
                    StepRow("From", settings.from.toString()) { up ->
                        onChange(settings.copy(from = stepTime(settings.from, up)))
                    }
                    StepRow("To", settings.to.toString()) { up ->
                        onChange(settings.copy(to = stepTime(settings.to, up)))
                    }
                }
            }
        }
        Text("Photos keep their own colours, and printed pages stay white.", color = Muted, fontSize = 13.sp)
    }
}

/** One choice of a few: the whole row picks it. */
@Composable
private fun ChoiceRow(
    label: String,
    selected: Boolean,
    onPick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .selectable(selected, role = Role.RadioButton, onClick = onPick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(selected, onClick = null, colors = RadioButtonDefaults.colors(unselectedColor = Muted))
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}
