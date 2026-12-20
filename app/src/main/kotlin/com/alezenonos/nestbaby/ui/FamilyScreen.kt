package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.family.memberLine
import com.alezenonos.nestbaby.logbook.SampleBaby
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.ui.theme.Muted

private const val NEW_CODE_DETAIL = "Make a new code; the current one stops working"

/**
 * Family and settings. With [family] the parents, the baby, the invite row and sign out are real;
 * without it (the draft over sample data) every row is a preview. The other rows do not act yet.
 */
@Composable
internal fun FamilyScreen(family: FamilyTab? = null) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Group("Parents") {
            if (family == null) {
                Setting("Alex (you)", "Owner · joined 16-10-2026", trailing = "You")
                Setting("Sam", "Parent · joined 17-10-2026")
                Setting("Invite code", "None active")
            } else {
                family.view.members.forEach { member ->
                    val you = member.userId == family.view.userId
                    Setting(member.displayName, memberLine(member), trailing = "You".takeIf { you })
                }
                if (family.view.isOwner) {
                    val live = family.invite
                    val detail = if (live == null) "Make a code for them to join" else NEW_CODE_DETAIL
                    Setting("Invite the other parent", detail, onClick = family.onInvite)
                    live?.let { InviteRow(it) }
                }
            }
        }
        Group("Baby") {
            val name = family?.view?.childName ?: SampleBaby.NAME
            Setting(name, "Born ${dateText(family?.view?.birthDate ?: SampleBaby.born)}")
            Setting("Bring in your history", "Import from another baby app: coming soon")
        }
        Group("This phone") {
            if (family == null) {
                Setting("Reminders", "Feed after 3 h · nudge after 6 h · quiet at night")
            } else {
                Setting("Reminders", family.reminders, onClick = family.onReminders)
            }
            if (family == null) {
                Setting("Sync", "Not connected in this draft: entries stay on this phone until you close the app")
            }
        }
        Group("Privacy") {
            Setting("Usage and crash reports", "Off until you opt in")
            Setting("Data is stored in the EU", "")
        }
        if (family == null) {
            Text("Draft build with sample data. Sign-in, sync and settings come next.", color = Muted, fontSize = 13.sp)
        } else {
            TextButton(onClick = family.onSignOut, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
        }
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
    onClick: (() -> Unit)? = null,
) {
    val tap = onClick?.let { Modifier.clickable(onClick = it) } ?: Modifier
    Row(
        modifier = Modifier.fillMaxWidth().then(tap).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (detail.isNotEmpty()) Text(detail, fontSize = 13.sp, color = Muted)
        }
        trailing?.let { ByBadge(it) }
        // Only a row that opens something gets the chevron, so information rows do not look tappable.
        if (onClick != null) {
            Icon(
                painterResource(R.drawable.ic_chevron),
                contentDescription = null,
                tint = Muted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** The owner's working invite code: how long it lasts, and a button to withdraw it. */
@Composable
private fun InviteRow(invite: LiveInvite) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(invite.line, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            invite.message?.let { Text(it, fontSize = 13.sp, color = Muted) }
        }
        TextButton(onClick = invite.onCancel) { Text("Cancel code") }
    }
}
