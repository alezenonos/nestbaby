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
import com.alezenonos.nestbaby.account.GoogleUnavailable
import com.alezenonos.nestbaby.account.Landing
import com.alezenonos.nestbaby.account.landing
import com.alezenonos.nestbaby.account.lastKnown
import com.alezenonos.nestbaby.exporting.CopiedBaby
import com.alezenonos.nestbaby.family.AccountDeletion
import com.alezenonos.nestbaby.family.BabyCorrection
import com.alezenonos.nestbaby.family.FamilyMember
import com.alezenonos.nestbaby.family.FamilyStep
import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.family.JoinNotices
import com.alezenonos.nestbaby.family.inviteLine
import com.alezenonos.nestbaby.family.joinNotice
import com.alezenonos.nestbaby.family.overTabs
import com.alezenonos.nestbaby.importing.SetupImport
import com.alezenonos.nestbaby.reminders.ReminderTap
import com.alezenonos.nestbaby.reminders.reminderSummary
import com.alezenonos.nestbaby.reports.Reports
import com.alezenonos.nestbaby.sync.AuthState
import com.alezenonos.nestbaby.sync.SignOutGuard
import com.alezenonos.nestbaby.sync.SignOutResult
import com.alezenonos.nestbaby.sync.backend.Backend
import com.alezenonos.nestbaby.sync.backend.GoogleSheet
import com.alezenonos.nestbaby.sync.lostChangesWarning
import com.alezenonos.nestbaby.ui.account.AccountHost
import com.alezenonos.nestbaby.ui.account.DeleteAccountDialog
import com.alezenonos.nestbaby.ui.account.Finishing
import com.alezenonos.nestbaby.ui.account.LoadingScreen
import com.alezenonos.nestbaby.ui.account.askingGoogle
import com.alezenonos.nestbaby.ui.exporting.CopyHost
import com.alezenonos.nestbaby.ui.exporting.copyNews
import com.alezenonos.nestbaby.ui.family.AskingAboutReactions
import com.alezenonos.nestbaby.ui.family.BabyDialog
import com.alezenonos.nestbaby.ui.family.FamilyHost
import com.alezenonos.nestbaby.ui.family.HealthHost
import com.alezenonos.nestbaby.ui.family.healthItems
import com.alezenonos.nestbaby.ui.importing.ImportHost
import com.alezenonos.nestbaby.ui.look.LocalScreen
import com.alezenonos.nestbaby.ui.night.NightHost
import com.alezenonos.nestbaby.ui.night.NightPlanHost
import com.alezenonos.nestbaby.ui.night.rememberNightDoor
import com.alezenonos.nestbaby.ui.reminders.RemindersHost
import com.alezenonos.nestbaby.ui.reports.LocalReports
import com.alezenonos.nestbaby.ui.reports.ReportsHost
import com.alezenonos.nestbaby.ui.reports.counted
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.launch
import java.time.Instant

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
    reports: Reports? = null,
    google: GoogleSheet? = null,
) {
    // Not the raw state: offline, a failed session refresh must not take a signed-in parent off Today.
    val known = remember { backend.authState.runningFold(AuthState.Unknown, ::lastKnown) }
    val auth by known.collectAsState(AuthState.Unknown)
    val userId = (auth as? AuthState.SignedIn)?.userId
    val inFamily by remember(userId) { userId?.let(backend::inFamily) ?: flowOf(null) }.collectAsState(null)
    val view by remember(userId) { userId?.let(backend::familyView) ?: flowOf(null) }.collectAsState(null)
    val family by flows.family.state.collectAsState()
    val signOut = signOutWithWarning(backend, flows.leaving)

    val unfinished by backend.unfinished.collectAsState(null)
    val landing = landing(auth, inFamily, familyReady = view != null, finished = unfinished == null)
    // Once signed in, start from the welcome screen the next time this phone is signed out. Not
    // while loading: a rotation passes through loading and must keep the screen being filled in.
    LaunchedEffect(userId) { if (userId != null) flows.account.show(AccountScreen.Welcome) }
    // Likewise the family screens start from the choice for the next parent without a family. Run
    // again when a request finishes: the tabs can appear before the answer that opens the invite screen.
    LaunchedEffect(landing, family.busy) {
        when (landing) {
            Landing.TODAY -> flows.family.tabsShowing()
            // Signed out: nothing about the last parent's family stays for the next one.
            Landing.WELCOME -> {
                flows.family.show(FamilyStep.Choice)
                flows.invite.forget()
                flows.joins.forget()
                flows.leaving.members.forget()
                flows.leaving.deletion.forget()
                flows.logging.parents?.forget()
                flows.setup?.forget()
            }
            else -> Unit
        }
    }
    // Over the tabs, done goes back to them; before them, it waits for the family's log.
    val inviteDone = { if (landing == Landing.TODAY) flows.family.show(FamilyStep.Choice) else flows.family.finish() }
    val familyHost: @Composable () -> Unit = {
        FullScreen {
            FamilyHost(flows.family, flows.setup, inviteDone, signOut) { flows.leaving.deletion.ask(view) }
        }
    }
    when (landing) {
        Landing.TODAY ->
            // The tabs stay underneath the invite screen, so what they hold (the open tab, a
            // running feed) is still there when the parent comes back.
            Box(modifier = Modifier.fillMaxSize()) {
                ReportsHost(reports) { Tabs(view, flows, signOut, taps) }
                SetupHost(flows.setup, flows.logging.parents, view)
                if (family.step.overTabs) familyHost()
            }
        Landing.WELCOME, Landing.FINISH ->
            FullScreen {
                val finishing = Finishing(unfinished, signOut) { flows.leaving.deletion.ask(view) }
                AccountHost(flows.account, System::currentTimeMillis, google, finishing)
            }
        Landing.CHOICE -> familyHost()
        // A parent who has just created the family keeps its invite screen while the family arrives.
        Landing.LOADING ->
            if (family.step is FamilyStep.Invite) {
                familyHost()
            } else {
                FullScreen { LoadingScreen(onSignOut = signOut.takeIf { userId != null }) }
            }
    }
    DeletionDialog(flows.leaving.deletion, google)
}

/** The question before deleting the account, over whichever screen asked it. */
@Composable
private fun DeletionDialog(
    deletion: AccountDeletion,
    google: GoogleSheet?,
) {
    val state by deletion.state.collectAsState()
    // A build that cannot ask Google says so instead of doing nothing.
    val onGoogle =
        askingGoogle(google, deletion::deleteWithGoogle) ?: { deletion.deleteWithGoogle(GoogleUnavailable) }
    state.question?.let { DeleteAccountDialog(it, state, deletion::delete, onGoogle, deletion::cancel) }
}

private const val INVITE_TICK_MILLIS = 60_000L

private fun invites(
    familyId: String,
    flows: Flows,
    live: LiveInvite?,
) = Invites(
    onParent = { flows.family.show(FamilyStep.Invite(familyId, code = null, firstTime = false)) },
    onGuest = { flows.family.show(FamilyStep.InviteGuest(familyId)) },
    live = live,
)

/**
 * The tabs over the signed-in family's entries, with [view] behind the header and the Family tab, opening
 * the form each tapped reminder asks for ([taps]). The Reminders screen and a [ParentScreen] open over them.
 */
@Composable
private fun Tabs(
    view: FamilyView?,
    flows: Flows,
    signOut: () -> Unit,
    taps: Flow<ReminderTap>,
) {
    val scheduler = flows.logging.reminders
    val tools = flows.logging.parents
    val access = LocalReports.current
    val screen = LocalScreen.current
    val settings = scheduler?.settings?.collectAsState()?.value
    var reminders by rememberSaveable { mutableStateOf(false) }
    var over by rememberSaveable { mutableStateOf<ParentScreen?>(null) }
    var baby by rememberSaveable { mutableStateOf(false) }
    val night = rememberNightDoor()
    val live = view?.takeIf { it.isOwner }?.let { liveInvite(it, flows) }
    val members = flows.leaving.members
    val changes by members.state.collectAsState()
    val name = members.name
    val naming = Naming(name.state.collectAsState().value, name::edit, name::save, name::cancel)
    val membership =
        Membership(members::remove, members::leave, changes.message, changes.busy, deleteFamily(view, flows), naming)
    val tab =
        view?.let {
            val summary = settings?.let(::reminderSummary) ?: "Off"
            val invites = invites(it.familyId, flows, live)
            val onHealth = { over = ParentScreen.HEALTH }
            val onNight = { over = ParentScreen.NIGHT }
            val open =
                Openers(
                    onReminders = { reminders = true },
                    onImport = { over = ParentScreen.IMPORT },
                    onCopy = { over = ParentScreen.COPY },
                    onDeleteAccount = { flows.leaving.deletion.ask(it) },
                    baby =
                        babyLinks(tools, it, { baby = true }, onHealth, onNight),
                    copies = copyNews(tools),
                )
            FamilyTab(it, invites, signOut, summary, open, membership).counted(access)
        }
    // A tapped reminder's form shows at once, not under another screen.
    val routed =
        remember(taps) {
            taps.onEach {
                reminders = false
                over = null
                baby = false
                night.close()
                access?.onClose?.invoke()
                screen?.onClose?.invoke()
                flows.setup?.forget()
                tools?.leave()
            }
        }
    AskingAboutReactions(flows.logging, view) { NestBabyApp(start = Start(taps = routed), family = tab, logging = it) }
    if (reminders && scheduler != null) {
        BackHandler { reminders = false }
        FullScreen { RemindersHost(scheduler, onBack = { reminders = false }) }
    }
    if (tools != null && view?.isGuest == false) {
        over?.let { ParentHost(it, tools, view) { over = null } }
        if (baby) BabyHost(tools.baby.correction, view) { baby = false }
        NightHost(night, tools.nights, view, flows.logging.store.book)
    }
    view?.let { JoinedNotice(it, flows.joins) }
}

/** A family started from another app's file goes straight on to bringing the file in. */
@Composable
private fun SetupHost(
    setup: SetupImport?,
    tools: ParentTools?,
    view: FamilyView?,
) {
    if (setup == null || tools == null || view == null) return
    val state by setup.state.collectAsState()
    if (state.importing) ParentHost(ParentScreen.IMPORT, tools, view) { setup.finish(view.familyId) }
}

/** The dialog that corrects [view]'s baby; closed once saved, when the phone already shows the change. */
@Composable
private fun BabyHost(
    correction: BabyCorrection,
    view: FamilyView,
    onDone: () -> Unit,
) {
    // As they were when it opened: the other parent's phone may correct them meanwhile.
    val before by rememberSaveable { mutableStateOf(view.childName to view.birthDate) }
    BabyDialog(before.first, before.second, correction.today(), onDone) { name, born ->
        if (correction.save(before, name, born)) onDone()
    }
}

/** The screens over the tabs that only a parent opens. */
private enum class ParentScreen { IMPORT, COPY, HEALTH, NIGHT }

@Composable
private fun ParentHost(
    screen: ParentScreen,
    tools: ParentTools,
    view: FamilyView,
    onBack: () -> Unit,
) = FullScreen {
    when (screen) {
        ParentScreen.IMPORT -> ImportHost(tools.imports, tools.savedPhotos, view.childName, onBack)
        ParentScreen.COPY -> {
            val baby = CopiedBaby(view.childName, view.birthDate, view.sex, view.early?.due)
            CopyHost(tools.copies, baby, onBack)
        }
        ParentScreen.NIGHT -> NightPlanHost(tools.nights, view, onBack)
        ParentScreen.HEALTH -> HealthHost(tools.baby, view, onBack)
    }
}

/** Deletes the family; null unless [view]'s member is its owner, alone in it, with nothing logged. */
@Composable
private fun deleteFamily(
    view: FamilyView?,
    flows: Flows,
): (() -> Unit)? {
    val book by flows.logging.store.book
        .collectAsState()
    val memories =
        flows.logging.memories
            ?.memories
            ?.collectAsState()
            ?.value
            .orEmpty()
    val canDelete = view?.canDelete(book.entries.size, memories.size, healthItems(flows.logging.parents).size) == true
    return flows.leaving.members::deleteFamily.takeIf { canDelete }
}

/** The family's working invite code for its owner ([owned]), asked of the server and kept current. */
@Composable
private fun liveInvite(
    owned: FamilyView,
    flows: Flows,
): LiveInvite? {
    val invite by flows.invite.state.collectAsState()
    val familyState by flows.family.state.collectAsState()
    // Refreshed every minute, so the invite's line counts down and goes when the invite ends.
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(INVITE_TICK_MILLIS)
            now = Instant.now()
        }
    }
    // Asked again when a code is made or someone joins, either of which changes the answer, and
    // every minute until the server has answered, for a phone that was offline when it first asked.
    val code = (familyState.step as? FamilyStep.Invite)?.code
    val again = now.takeUnless { invite.heard }
    LaunchedEffect(owned.familyId, owned.members.size, code, again) { flows.invite.check(owned.familyId) }
    return invite.endsAt?.let { ends -> inviteLine(ends, now, invite.forWhom) }?.let { line ->
        LiveInvite(line, invite.message) { flows.invite.cancel(owned.familyId) }
    }
}

/** Tells the parent, until they tap OK, that someone new is in the family. */
@Composable
private fun JoinedNotice(
    view: FamilyView,
    joins: JoinNotices,
) {
    var joined by remember { mutableStateOf(emptyList<FamilyMember>()) }
    LaunchedEffect(view) { joined = joins.joined(view) }
    val notice = joinNotice(joined, view.childName) ?: return
    val read = {
        joins.acknowledge(view)
        joined = emptyList()
    }
    AlertDialog(
        onDismissRequest = read,
        title = { Text(notice.title) },
        text = { Text(notice.text) },
        confirmButton = { TextButton(onClick = read) { Text("OK") } },
    )
}

/**
 * Signs the parent out, asking first when changes that have not uploaded, or photos, would be lost (sync
 * design, "On the phone").
 */
@Composable
private fun signOutWithWarning(
    backend: Backend,
    leaving: Leaving,
): () -> Unit {
    val scope = rememberCoroutineScope()
    val guard = remember(backend, leaving) { SignOutGuard(leaving.changes, leaving.photos, backend) }
    var waiting by remember { mutableStateOf<SignOutResult.WouldLose?>(null) }
    var leavingNow by remember { mutableStateOf(false) }
    val signOut = { discardPending: Boolean ->
        scope.launch {
            leavingNow = true
            try {
                waiting = guard.signOut(discardPending) as? SignOutResult.WouldLose
            } finally {
                leavingNow = false
            }
        }
    }
    // Over everything, so nothing is logged after the count and lost with the phone's copy.
    if (leavingNow) SigningOut()
    waiting?.let { lost ->
        AlertDialog(
            onDismissRequest = { waiting = null },
            title = { Text("Sign out?") },
            text = { Text(lostChangesWarning(lost)) },
            confirmButton = {
                TextButton(onClick = {
                    waiting = null
                    signOut(true)
                }) { Text("Sign out anyway") }
            },
            dismissButton = { TextButton(onClick = { waiting = null }) { Text("Cancel") } },
        )
    }
    return { signOut(false) }
}
