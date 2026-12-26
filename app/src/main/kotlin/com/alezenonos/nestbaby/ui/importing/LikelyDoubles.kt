package com.alezenonos.nestbaby.ui.importing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.importing.ImportSummary
import com.alezenonos.nestbaby.importing.doublesText
import com.alezenonos.nestbaby.importing.fileText
import com.alezenonos.nestbaby.importing.hereText
import com.alezenonos.nestbaby.importing.title
import com.alezenonos.nestbaby.ui.Card
import com.alezenonos.nestbaby.ui.SectionLabel

// More at once would make the screen slow.
private const val SHOWN_AT_ONCE = 100

/** The new records that look like ones already in the log, each with a tick while it is left out. */
@Composable
internal fun Doubles(
    summary: ImportSummary,
    onLeaveOut: (id: String, leave: Boolean) -> Unit,
) {
    var shown by rememberSaveable { mutableIntStateOf(SHOWN_AT_ONCE) }
    SectionLabel("Already in the log?")
    Text(doublesText(summary.doubles.size), fontSize = 15.sp, lineHeight = 22.sp)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column {
            summary.doubles.take(shown).forEach { double ->
                val left = double.id !in summary.separate
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .toggleable(left, role = Role.Checkbox) { onLeaveOut(double.id, it) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = left, onCheckedChange = null)
                    Column {
                        Text(double.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Quiet(double.fileText)
                        Quiet(double.hereText)
                    }
                }
            }
        }
    }
    val more = summary.doubles.size - shown
    if (more > 0) TextButton(onClick = { shown += SHOWN_AT_ONCE }) { Text("Show more ($more not shown)") }
}
