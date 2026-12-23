package com.alezenonos.nestbaby.ui.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.reports.ReportsState
import com.alezenonos.nestbaby.ui.Card
import com.alezenonos.nestbaby.ui.FormScreen
import com.alezenonos.nestbaby.ui.SectionLabel
import com.alezenonos.nestbaby.ui.SwitchRow
import com.alezenonos.nestbaby.ui.theme.Muted

private const val IN_A_CRASH_REPORT =
    "The type of error and where in our code, never its wording. Whether the app closed, and when. " +
        "The app and Android versions, and the phone's make and model. " +
        "The place in the code can show which form was open, not what was typed."

private const val IN_A_SUMMARY =
    "Roughly how many days you opened the app, how many entries you saved and how often syncing had a problem. " +
        "Which of these you used: feeding, nappies, growth, memories, reminders, import, save a copy, invites. " +
        "Which forms you left unsaved. The app version."

private const val NEVER_SENT =
    "Names, email, the baby's birth date, notes, photos, amounts, doses, or when anything was logged. " +
        "The summary does not say whether you use the medicine, temperature or vaccine forms."

/** Asks a parent, once, whether the app may send reports. The three answers look the same. */
@Composable
internal fun ReportsCard(
    onDetails: () -> Unit,
    onChoose: (crashes: Boolean, usage: Boolean) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Help us fix problems?", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                "NestBaby can tell us when it breaks and, once a week, which parts you use. " +
                    "Never names, notes, photos or what you log.",
                fontSize = 15.sp,
            )
            TextButton(onClick = onDetails) { Text("See exactly what is sent") }
            Answer("Share both") { onChoose(true, true) }
            Answer("Only crash reports") { onChoose(true, false) }
            Answer("No thanks") { onChoose(false, false) }
        }
    }
}

@Composable
private fun Answer(
    label: String,
    onClick: () -> Unit,
) = OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) { Text(label, fontSize = 15.sp) }

/** The two switches, what each sends, and the last reports this phone sent. */
@Composable
internal fun ReportsScreen(
    state: ReportsState,
    onBack: () -> Unit,
    onChoose: (crashes: Boolean, usage: Boolean) -> Unit,
) {
    FormScreen(title = "Usage and crash reports", onBack = onBack, bottom = {}) {
        Text("For this phone only. The other parent chooses their own.", color = Muted, fontSize = 14.sp)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column {
                SwitchRow("Crash reports", "When the app breaks", state.crashes) { onChoose(it, state.usage) }
                SwitchRow("Usage summary", "Once a week", state.usage) { onChoose(state.crashes, it) }
            }
        }
        Section("In a crash report", listOf(IN_A_CRASH_REPORT))
        Section("In a usage summary", listOf(IN_A_SUMMARY))
        Section("Never sent", listOf(NEVER_SENT))
        state.lastCrash?.let { Section("Last crash report sent", it) }
        state.lastSummary?.let { Section("Last summary sent", it) }
        state.number?.let {
            Section(
                "Your random number",
                listOf(
                    it,
                    "Sent with each report and not linked to your account. " +
                        "Send it to us to have your reports deleted.",
                ),
            )
        }
    }
}

@Composable
private fun Section(
    title: String,
    lines: List<String>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(title)
        Card(modifier = Modifier.fillMaxWidth()) {
            SelectionContainer {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    lines.forEach { Text(it, fontSize = 15.sp) }
                }
            }
        }
    }
}
