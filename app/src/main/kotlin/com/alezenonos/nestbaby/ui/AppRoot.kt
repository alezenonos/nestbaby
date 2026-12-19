package com.alezenonos.nestbaby.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.alezenonos.nestbaby.account.AccountScreen
import com.alezenonos.nestbaby.account.Landing
import com.alezenonos.nestbaby.account.landing
import com.alezenonos.nestbaby.account.lastKnown
import com.alezenonos.nestbaby.family.FamilyStep
import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.reminders.ReminderTap
import com.alezenonos.nestbaby.reminders.reminderSummary
import com.alezenonos.nestbaby.sync.AuthState
import com.alezenonos.nestbaby.sync.SignOutGuard
import com.alezenonos.nestbaby.sync.SignOutResult
import com.alezenonos.nestbaby.sync.backend.Backend
import com.alezenonos.nestbaby.sync.lostChangesWarning
import com.alezenonos.nestbaby.ui.account.AccountHost
import com.alezenonos.nestbaby.ui.account.LoadingScreen
import com.alezenonos.nestbaby.ui.family.FamilyHost
import com.alezenonos.nestbaby.ui.reminders.RemindersHost
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.launch

/**
 * The app behind a real account: the welcome and sign-in screens for a signed-out parent, the
 * baby profile, invite and join screens for a parent without a family, and the tabs once they are
 * in one.
 */
@Composable
fun AppRoot(
    backend: Backend,
    flows: Flows,
    taps: Flow<ReminderTap> = emptyFlow(),
) {
    // Not the raw state: offline, a failed session refresh must not take a signed-in parent off Today.
    val known = remember { backend.authState.runningFold(AuthState.Unknown, ::lastKnown) }
    val auth by known.collectAsState(AuthState.Unknown)
    val userId = (auth as? AuthState.SignedIn)?.userId
    val inFamily by remember(userId) { userId?.let(backend::inFamily) ?: flowOf(null) }.collectAsState(null)
    val view by remember(userId) { userId?.let(backend::familyView) ?: flowOf(null) }.collectAsState(null)
    val family by flows.family.state.collectAsState()
    val signOut = signOutWithWarning(backend)

    val landing = landing(auth, inFamily, familyReady = view != null)
    // Once signed in, start from the welcome screen the next time this phone is signed out. Not
    // while loading: a rotation passes through loading and must keep the screen being filled in.
    LaunchedEffect(userId) { if (userId != null) flows.account.show(AccountScreen.Welcome) }
    // Likewise the family screens start from the choice for the next parent without a family. Run
    // again when a request finishes: the tabs can appear before the answer that opens the invite screen.
    LaunchedEffect(landing, family.busy) {
        when (landing) {
            Landing.TODAY -> flows.family.tabsShowing()
            Landing.WELCOME -> flows.family.show(FamilyStep.Choice)
            else -> Unit
        }
    }
    // Over the tabs, done goes back to them; before them, it waits for the family's log.
    val inviteDone = { if (landing == Landing.TODAY) flows.family.show(FamilyStep.Choice) else flows.family.finish() }
    val familyHost: @Composable () -> Unit = {
        FullScreen { FamilyHost(flows.family, onInviteDone = inviteDone, onSignOut = signOut) }
    }
    when (landing) {
        Landing.TODAY ->
            // The tabs stay underneath the invite screen, so what they hold (the open tab, a
            // running feed) is still there when the parent comes back.
            Box(modifier = Modifier.fillMaxSize()) {
                Tabs(view, flows, signOut, taps)
                if (family.step is FamilyStep.Invite) familyHost()
            }
        Landing.WELCOME -> FullScreen { AccountHost(flows.account, System::currentTimeMillis) }
        Landing.CHOICE -> familyHost()
        // A parent who has just created the family keeps its invite screen while the family arrives.
        Landing.LOADING ->
            if (family.step is FamilyStep.Invite) {
                familyHost()
            } else {
                FullScreen { LoadingScreen(onSignOut = signOut.takeIf { userId != null }) }
            }
    }
}

/**
 * The tabs over the signed-in family's entries, with [view] behind the header and the Family tab, opening
 * the form each tapped reminder asks for ([taps]). The Reminders screen opens over them.
 */
@Composable
private fun Tabs(
    view: FamilyView?,
    flows: Flows,
    signOut: () -> Unit,
    taps: Flow<ReminderTap>,
) {
    val scheduler = flows.logging.reminders
    val settings = scheduler?.settings?.collectAsState()?.value
    var reminders by rememberSaveable { mutableStateOf(false) }
    val tab =
        view?.let {
            val invite = FamilyStep.Invite(it.familyId, code = null, firstTime = false)
            val summary = settings?.let(::reminderSummary) ?: "Off"
            FamilyTab(it, { flows.family.show(invite) }, signOut, summary, onReminders = { reminders = true })
        }
    // A tapped reminder's form shows at once, not under the Reminders screen.
    val routed = remember(taps) { taps.onEach { reminders = false } }
    NestBabyApp(start = Start(taps = routed), family = tab, logging = flows.logging)
    if (reminders && scheduler != null) {
        BackHandler { reminders = false }
        FullScreen { RemindersHost(scheduler, onBack = { reminders = false }) }
    }
}

/**
 * Signs the parent out, asking first when changes that have not uploaded would be lost (sync
 * design, "On the phone").
 */
@Composable
private fun signOutWithWarning(backend: Backend): () -> Unit {
    val scope = rememberCoroutineScope()
    val guard = remember(backend) { SignOutGuard(backend, backend) }
    var waiting by remember { mutableStateOf<Int?>(null) }
    waiting?.let { count ->
        AlertDialog(
            onDismissRequest = { waiting = null },
            title = { Text("Sign out?") },
            text = { Text(lostChangesWarning(count)) },
            confirmButton = {
                TextButton(onClick = {
                    waiting = null
                    scope.launch { guard.signOut(discardPending = true) }
                }) { Text("Sign out anyway") }
            },
            dismissButton = { TextButton(onClick = { waiting = null }) { Text("Cancel") } },
        )
    }
    return {
        scope.launch {
            val result = guard.signOut(discardPending = false)
            if (result is SignOutResult.WouldLose) waiting = result.count
        }
    }
}
