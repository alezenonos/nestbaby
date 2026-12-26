package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.family.deleteFamilyQuestion
import com.alezenonos.nestbaby.family.leaveQuestion
import com.alezenonos.nestbaby.family.memberLine
import com.alezenonos.nestbaby.family.removeQuestion
import com.alezenonos.nestbaby.logbook.SampleBaby
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.ui.account.DeleteAccountButton
import com.alezenonos.nestbaby.ui.account.Message
import com.alezenonos.nestbaby.ui.look.ScreenSetting
import com.alezenonos.nestbaby.ui.reports.ReportsSetting
import com.alezenonos.nestbaby.ui.theme.Muted

private const val NO_CODE_DETAIL = "Make a code for them to join"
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
        // What the owner or the leaving member is asked before a membership ends; null when nothing is.
        var asking by remember { mutableStateOf<Ending?>(null) }
        if (family == null) {
            Group("Parents") {
                Setting("Alex (you)", "Owner · joined 16-10-2026", trailing = "You")
                Setting("Sam", "Parent · joined 17-10-2026")
                Setting("Invite code", "None active")
            }
        } else {
            // A guest's phone holds no parent, so it shows no empty group for them.
            if (!family.view.isGuest) Group("Parents") { Parents(family) { asking = it } }
            Guests(family) { asking = it }
        }
        Group("Baby") {
            val name = family?.view?.childName ?: SampleBaby.NAME
            val links = family?.open?.baby
            // Only a parent can correct the baby's profile; the server refuses a guest.
            val correct = links?.onCorrect.takeUnless { family?.view?.isGuest == true }
            val born = dateText(family?.view?.birthDate ?: SampleBaby.born)
            Setting(name, "Born $born", onClick = correct)
            // The health profile, bringing in history and saving a copy are for parents (guest accounts design).
            if (family?.view?.isGuest != true) {
                val health = links?.health ?: HealthLink()
                Setting("Health profile", health.summary, onClick = health.onOpen.takeIf { family != null })
                val source = "From another baby app's file, or a saved copy"
                Setting("Bring in your history", source, onClick = family?.open?.onImport)
                Setting("Save a copy", "The whole log as one file you keep", onClick = family?.open?.onCopy)
            }
        }
        FestiveGroup(family)
        Group("This phone") {
            if (family == null) {
                Setting("Reminders", "Feed after 3 h · nudge after 6 h · quiet at night")
            } else {
                Setting("Reminders", family.reminders, onClick = family.open.onReminders)
            }
            ScreenSetting()
            if (family == null) {
                Setting("Sync", "Not connected in this draft: entries stay on this phone until you close the app")
            }
        }
        Group("Privacy") {
            ReportsSetting(family)
            Setting("Data is stored in the EU", "")
        }
        if (family == null) {
            Text("Draft build with sample data. Sign-in, sync and settings come next.", color = Muted, fontSize = 13.sp)
        } else {
            family.membership.message?.let { Text(it, color = Muted, fontSize = 13.sp) }
            EndButton(family) { asking = it }
            TextButton(onClick = family.onSignOut, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
            DeleteAccountButton(family.open.onDeleteAccount)
        }
        asking?.let { EndingDialog(it) { asking = null } }
        if (family != null && family.membership.naming.state.editing) {
            NameDialog(family.view.nameOf(family.view.userId), family.membership.naming)
        }
    }
}

/** Asks the signed-in member for their new name, starting from the [current] one. */
@Composable
private fun NameDialog(
    current: String,
    naming: Naming,
) {
    var name by rememberSaveable { mutableStateOf(current) }
    val busy = naming.state.busy
    AlertDialog(
        onDismissRequest = naming.onCancel,
        title = { Text("Your name") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("It shows next to everything you log, earlier entries too.", color = Muted, fontSize = 13.sp)
                Message(naming.state.message)
            }
        },
        confirmButton = { TextButton(onClick = { naming.onSave(name) }, enabled = !busy) { Text("Save") } },
        dismissButton = { TextButton(onClick = naming.onCancel, enabled = !busy) { Text("Cancel") } },
    )
}

/**
 * "Leave this family" for a parent or guest; for an owner, deleting the family while it is still
 * empty. Both ask first through [onAsk]. Nothing for an owner whose family is in use.
 */
@Composable
private fun EndButton(
    family: FamilyTab,
    onAsk: (Ending) -> Unit,
) {
    val name = family.view.childName
    val delete = family.membership.onDelete
    val (label, ending) =
        when {
            !family.view.isOwner ->
                "Leave this family" to Ending(leaveQuestion(name), "Leave", family.membership.onLeave)
            delete != null ->
                "Made by mistake? Delete this family" to Ending(deleteFamilyQuestion(name), "Delete", delete)
            else -> return
        }
    TextButton(
        onClick = { onAsk(ending) },
        enabled = !family.membership.busy,
        modifier = Modifier.fillMaxWidth(),
    ) { Text(label) }
}

/** Asks [ending]'s question once: its action runs it, Cancel or tapping outside does nothing. */
@Composable
private fun EndingDialog(
    ending: Ending,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(ending.question, fontSize = 16.sp) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                ending.onConfirm()
            }) { Text(ending.action) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** A membership about to end: the [question] asked first, the confirm button's [action], and what it does. */
private class Ending(
    val question: String,
    val action: String,
    val onConfirm: () -> Unit,
)

/** The family's parents, and for its owner the invite for the other parent while there is only one. */
@Composable
private fun Parents(
    family: FamilyTab,
    onAsk: (Ending) -> Unit,
) {
    Members(family, guests = false, onAsk)
    if (family.view.isOwner && family.view.canInviteParent) {
        Setting("Invite the other parent", inviteDetail(family), onClick = family.invites.onParent)
    }
}

/** The family's guests, with the owner's guest invite; nothing for a parent in a family without guests. */
@Composable
private fun Guests(
    family: FamilyTab,
    onAsk: (Ending) -> Unit,
) {
    val owner = family.view.isOwner
    if (!owner && family.view.members.none { it.isGuest }) return
    Group("Guests") {
        Members(family, guests = true, onAsk)
        if (owner) {
            Setting("Invite a guest", inviteDetail(family), onClick = family.invites.onGuest)
        }
    }
    // One code works at a time, whether it is for a parent or a guest, so it has its own group
    // instead of sitting under the parents or the guests.
    family.invites.live?.let { live -> Group("Invite code") { InviteRow(live) } }
}

/**
 * The family's guests, or its parents, each with their line; "You" marks the one signed in. The
 * owner gets Remove on everyone else, which asks first through [onAsk]. Tapping your own row changes
 * your name.
 */
@Composable
private fun Members(
    family: FamilyTab,
    guests: Boolean,
    onAsk: (Ending) -> Unit,
) {
    family.view.members.filter { it.isGuest == guests }.forEach { member ->
        val you = member.userId == family.view.userId
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                val naming = family.membership.naming
                val rename = naming.onEdit.takeIf { you }
                Setting(member.displayName, memberLine(member), trailing = "You".takeIf { you }, onClick = rename)
            }
            if (family.view.isOwner && !you) {
                val question = removeQuestion(member.displayName, family.view.childName)
                val remove = Ending(question, "Remove") { family.membership.onRemove(member.userId) }
                TextButton(
                    onClick = { onAsk(remove) },
                    enabled = !family.membership.busy,
                    modifier = Modifier.padding(end = 8.dp),
                ) { Text("Remove") }
            }
        }
    }
}

private fun inviteDetail(family: FamilyTab) = if (family.invites.live == null) NO_CODE_DETAIL else NEW_CODE_DETAIL

@Composable
internal fun Group(
    title: String,
    rows: @Composable () -> Unit,
) {
    Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(title)
        Card(modifier = Modifier.fillMaxWidth()) { Column { rows() } }
    }
}

@Composable
internal fun Setting(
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
