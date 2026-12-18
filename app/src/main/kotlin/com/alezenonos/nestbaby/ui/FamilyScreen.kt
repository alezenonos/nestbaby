package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.logbook.SampleBaby
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.ui.theme.Muted

/** Family and settings. In the draft every row is a preview: nothing here acts yet. */
@Composable
internal fun FamilyScreen() {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Group("Parents") {
            Setting("Alex (you)", "Owner · joined 16-10-2026", trailing = "You")
            Setting("Sam", "Parent · joined 17-10-2026")
            Setting("Invite code", "None active")
        }
        Group("Baby") {
            Setting(SampleBaby.NAME, "Born ${dateText(SampleBaby.born)}")
            Setting("Bring in your history", "Import records from another baby app")
        }
        Group("This phone") {
            Setting("Reminders", "Feed after 3 h · nudge after 6 h · quiet at night")
            Setting("Sync", "Not connected in this draft: entries stay on this phone until you close the app")
        }
        Group("Privacy") {
            Setting("Usage and crash reports", "Off until you opt in")
            Setting("Data is stored in the EU", "")
        }
        Text("Draft build with sample data. Sign-in, sync and settings come next.", color = Muted, fontSize = 13.sp)
    }
}

@Composable
private fun Group(
    title: String,
    rows: @Composable () -> Unit,
) {
    Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(title)
        Card(modifier = Modifier.fillMaxWidth()) { Column { rows() } }
    }
}

@Composable
private fun Setting(
    title: String,
    detail: String,
    trailing: String? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (detail.isNotEmpty()) Text(detail, fontSize = 13.sp, color = Muted)
        }
        trailing?.let { ByBadge(it) }
    }
}
