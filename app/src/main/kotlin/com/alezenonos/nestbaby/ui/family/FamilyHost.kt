package com.alezenonos.nestbaby.ui.family

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.alezenonos.nestbaby.family.FamilyFlow
import com.alezenonos.nestbaby.family.FamilyStep
import com.alezenonos.nestbaby.family.shareText
import com.alezenonos.nestbaby.importing.SetupImport
import com.alezenonos.nestbaby.importing.SetupState
import com.alezenonos.nestbaby.ui.account.FormStatus
import com.alezenonos.nestbaby.ui.importing.ANY_FILE
import com.alezenonos.nestbaby.ui.importing.read

/**
 * The baby profile, invite and join screens, driven by [flow], with [setup] for a baby that comes from
 * another app. [onInviteDone] leaves the invite screen.
 */
@Composable
internal fun FamilyHost(
    flow: FamilyFlow,
    setup: SetupImport?,
    onInviteDone: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    val state by flow.state.collectAsState()
    val status = FormStatus(state.message, state.busy)
    // Any way on from the choice, or back to it, leaves a file chosen before behind.
    val go = { step: FamilyStep ->
        setup?.forget()
        flow.show(step)
    }
    val toChoice = { go(FamilyStep.Choice) }
    val context = LocalContext.current

    when (val step = state.step) {
        FamilyStep.Choice -> ChoiceHost(setup, go, onSignOut, onDeleteAccount)
        FamilyStep.Profile -> {
            BackHandler(onBack = toChoice)
            BabyProfileScreen(status, flow.today(), ProfileActions(toChoice, flow::saveProfile))
        }
        is FamilyStep.FoundProfile -> {
            BackHandler(onBack = toChoice)
            BabyProfileScreen(status, flow.today(), ProfileActions(toChoice, flow::saveProfile), found = step.baby)
        }
        FamilyStep.Join -> {
            BackHandler(onBack = toChoice)
            JoinScreen(status, onBack = toChoice) { code -> flow.join(code) }
        }
        is FamilyStep.WhoAreYou -> {
            val toJoin = { flow.show(FamilyStep.Join) }
            BackHandler(onBack = toJoin)
            WhoAreYouScreen(status, onBack = toJoin) { who -> flow.joinAs(who) }
        }
        is FamilyStep.InviteGuest -> {
            BackHandler(onBack = onInviteDone)
            InviteGuestScreen(onBack = onInviteDone) { who -> flow.inviteGuestAs(who) }
        }
        is FamilyStep.Invite -> {
            BackHandler(onBack = onInviteDone)
            val share = { code: String ->
                val send =
                    Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, shareText(code, step.guest))
                context.startActivity(Intent.createChooser(send, null))
            }
            val actions = InviteActions(onCreate = { flow.createCode() }, onShare = share, onDone = onInviteDone)
            InviteScreen(step, status, actions)
        }
        FamilyStep.Settling -> SettlingScreen(onSignOut)
    }
}

/** The choice of a parent without a family. [go] opens another screen; [setup] takes the file they pick. */
@Composable
private fun ChoiceHost(
    setup: SetupImport?,
    go: (FamilyStep) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    val resolver = LocalContext.current.contentResolver
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { setup?.choose { resolver.read(it) } }
        }
    val file = setup?.state?.collectAsState()?.value ?: SetupState()
    ChoiceScreen(
        FormStatus(file.message, file.reading),
        ChoiceActions(
            onCreate = { go(FamilyStep.Profile) },
            onImport = { picker.launch(ANY_FILE) },
            onJoin = { go(FamilyStep.Join) },
            onSignOut = onSignOut,
            onDeleteAccount = onDeleteAccount,
        ),
    )
}
