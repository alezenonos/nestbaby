package com.alezenonos.nestbaby.ui.family

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.family.FamilyStep
import com.alezenonos.nestbaby.family.FoundBaby
import com.alezenonos.nestbaby.family.Relationship
import com.alezenonos.nestbaby.family.groupedCode
import com.alezenonos.nestbaby.logbook.Sex
import com.alezenonos.nestbaby.logbook.dateText
import com.alezenonos.nestbaby.ui.Card
import com.alezenonos.nestbaby.ui.DateDialog
import com.alezenonos.nestbaby.ui.FormScreen
import com.alezenonos.nestbaby.ui.OptionalChoices
import com.alezenonos.nestbaby.ui.SaveButton
import com.alezenonos.nestbaby.ui.SectionLabel
import com.alezenonos.nestbaby.ui.account.DeleteAccountButton
import com.alezenonos.nestbaby.ui.account.FormStatus
import com.alezenonos.nestbaby.ui.account.Message
import com.alezenonos.nestbaby.ui.account.SecondaryButton
import com.alezenonos.nestbaby.ui.theme.Muted
import java.time.LocalDate

/** What a parent without a family can do. */
internal class ChoiceActions(
    val onCreate: () -> Unit = {},
    val onImport: () -> Unit = {},
    val onJoin: () -> Unit = {},
    val onSignOut: () -> Unit = {},
    val onDeleteAccount: () -> Unit = {},
)

/**
 * Signed in without a family: create the baby's profile, bring the baby from another app's file, or join
 * with an invite code. [status] is about the file.
 */
@Composable
internal fun ChoiceScreen(
    status: FormStatus,
    actions: ChoiceActions,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.weight(1f))
        Text("You're in", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            "Only one parent sets up the baby. If the other parent has already started, ask them for an " +
                "invite code.",
            fontSize = 16.sp,
            color = Muted,
        )
        Spacer(Modifier.height(8.dp))
        SaveButton("Create your baby's profile", onClick = actions.onCreate)
        val bring = if (status.busy) "Reading the file…" else "Bring my baby from another app"
        SecondaryButton(bring, enabled = !status.busy, onClick = actions.onImport)
        SecondaryButton("I have an invite code", onClick = actions.onJoin)
        Message(status.message)
        Spacer(Modifier.weight(1f))
        TextButton(onClick = actions.onSignOut, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
        DeleteAccountButton(actions.onDeleteAccount)
    }
}

/** What the parent can do on the baby's profile; [onSubmit] gets null for what was not picked. */
internal class ProfileActions(
    val onBack: () -> Unit = {},
    val onSubmit: (name: String, born: LocalDate?, sex: Sex?) -> Unit = { _, _, _ -> },
)

/**
 * The baby's name, birth date and, if the parent wants, sex; filled in with the baby [found] in a file. The
 * date is picked on a calendar that opens on [today] and offers no later day.
 */
@Composable
internal fun BabyProfileScreen(
    status: FormStatus,
    today: LocalDate,
    actions: ProfileActions,
    startPicking: Boolean = false,
    found: FoundBaby? = null,
) {
    var name by rememberSaveable { mutableStateOf(found?.name.orEmpty()) }
    var born by rememberSaveable { mutableStateOf(found?.born) }
    var sex by rememberSaveable { mutableStateOf(found?.sex) }
    var picking by rememberSaveable { mutableStateOf(startPicking) }
    FormScreen(
        title = if (found == null) "Your baby's profile" else "Is this your baby?",
        onBack = actions.onBack,
        bottom = {
            val save = if (found == null) "Save" else "Yes, continue"
            SaveButton(save, enabled = !status.busy) { actions.onSubmit(name, born, sex) }
        },
    ) {
        if (found != null) Text("We found this in your file. Change anything that is wrong.", color = Muted)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Baby's name") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth(),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionLabel("Birth date")
            OutlinedButton(onClick = { picking = true }) {
                Text(born?.let(::dateText) ?: "Pick a date", fontSize = 16.sp)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionLabel("Sex (optional)")
            OptionalChoices(Sex.entries.map { it to it.label }, sex) { sex = it }
            Text("Used for the growth curves. You can leave it out and add it later.", color = Muted)
        }
        Text("This starts your family's log with you as its owner. You need a connection.", color = Muted)
        Message(status.message)
    }
    if (picking) {
        DateDialog(born ?: today, LocalDate.MIN..today, confirm = "Done", onDismiss = { picking = false }) {
            born = it
            picking = false
        }
    }
}

@Composable
internal fun JoinScreen(
    status: FormStatus,
    onBack: () -> Unit,
    onSubmit: (code: String) -> Unit,
) {
    var code by rememberSaveable { mutableStateOf("") }
    FormScreen(
        title = "Join with a code",
        onBack = onBack,
        bottom = { SaveButton("Join", enabled = !status.busy) { onSubmit(code) } },
    ) {
        OutlinedTextField(
            value = code,
            onValueChange = { code = it },
            label = { Text("Invite code") },
            supportingText = { Text("10 characters. Capitals and spaces don't matter") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            modifier = Modifier.fillMaxWidth(),
        )
        Text("Ask the parent who started the log for a code. It is in their Family tab.", color = Muted)
        Message(status.message)
    }
}

/** The guest says who they are to the baby, when their code does not say. */
@Composable
internal fun WhoAreYouScreen(
    status: FormStatus,
    onBack: () -> Unit,
    onPick: (Relationship) -> Unit,
) {
    FormScreen(title = "Who are you to the baby?", onBack = onBack, bottom = {}) {
        Text("You are joining as a guest. The parents see this next to your name.", color = Muted)
        Relationship.entries.forEach { choice ->
            SecondaryButton(choice.label, enabled = !status.busy) { onPick(choice) }
        }
        Message(status.message)
    }
}

/** The owner says who the guest is, or leaves it to the guest. */
@Composable
internal fun InviteGuestScreen(
    onBack: () -> Unit,
    onPick: (Relationship?) -> Unit,
) {
    FormScreen(title = "Invite a guest", onBack = onBack, bottom = {}) {
        Text(
            "A guest can see and add to the log, but not memories or other people's names. Who are you inviting?",
            color = Muted,
        )
        Relationship.entries.forEach { choice -> SecondaryButton(choice.label) { onPick(choice) } }
        TextButton(onClick = { onPick(null) }, modifier = Modifier.fillMaxWidth()) { Text("Let them choose") }
    }
}

/** The invite screen's title and opening line, for the other parent or for a guest. */
internal fun inviteWords(invite: FamilyStep.Invite): Pair<String, String> {
    val who = invite.relationship?.label
    return when {
        !invite.guest ->
            "Invite the other parent" to
                "The other parent creates their own account, then types this code to see and add to the same log."
        who == null ->
            "Invite a guest" to
                "The guest creates their own account, types this code and says who they are. They can see and " +
                "add to the log, but not memories or other people's names."
        else ->
            "Invite a guest" to
                "They create their own account, then type this code to join as: $who. They can see and add to " +
                "the log, but not memories or other people's names."
    }
}

/** What the parent can do on the invite screen. */
internal class InviteActions(
    val onCreate: () -> Unit,
    val onShare: (code: String) -> Unit,
    val onDone: () -> Unit,
)

/** Create an invite code for the other parent or a guest and share it. */
@Composable
internal fun InviteScreen(
    invite: FamilyStep.Invite,
    status: FormStatus,
    actions: InviteActions,
) {
    val code = invite.code
    val (title, opening) = inviteWords(invite)
    FormScreen(
        title = title,
        onBack = actions.onDone,
        bottom = {
            if (code == null) {
                SaveButton("Create an invite code", enabled = !status.busy, onClick = actions.onCreate)
            } else {
                SaveButton("Share code") { actions.onShare(code) }
                SecondaryButton("Make a new code", enabled = !status.busy, onClick = actions.onCreate)
            }
            TextButton(onClick = actions.onDone, modifier = Modifier.fillMaxWidth()) {
                Text(if (invite.firstTime && code == null) "Skip for now" else "Done")
            }
        },
    ) {
        Text(opening, color = Muted)
        if (code != null) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    groupedCode(code),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                )
            }
            Text("It works once and lasts 72 hours. Making a new code withdraws this one.", color = Muted)
        } else {
            Text("A code works once and lasts 72 hours. Making a new one withdraws any earlier code.", color = Muted)
        }
        Message(status.message)
    }
}

/** Shown after creating or joining a family, until the phone has the family's log. */
@Composable
internal fun SettlingScreen(onSignOut: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Text("Getting your family's log…", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "This needs a connection. Everything logged so far appears when it arrives.",
            color = Muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onSignOut) { Text("Sign out") }
    }
}
