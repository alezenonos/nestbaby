package com.alezenonos.nestbaby.ui.family

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.alezenonos.nestbaby.family.FamilyFlow
import com.alezenonos.nestbaby.family.FamilyStep
import com.alezenonos.nestbaby.family.shareText
import com.alezenonos.nestbaby.ui.account.FormStatus

/**
 * The baby profile, invite and join screens, driven by [flow]. [onInviteDone] leaves the invite
 * screen.
 */
@Composable
internal fun FamilyHost(
    flow: FamilyFlow,
    onInviteDone: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    val state by flow.state.collectAsState()
    val status = FormStatus(state.message, state.busy)
    val toChoice = { flow.show(FamilyStep.Choice) }
    val context = LocalContext.current

    when (val step = state.step) {
        FamilyStep.Choice ->
            ChoiceScreen(
                onCreate = { flow.show(FamilyStep.Profile) },
                onJoin = { flow.show(FamilyStep.Join) },
                onSignOut = onSignOut,
                onDeleteAccount = onDeleteAccount,
            )
        FamilyStep.Profile -> {
            BackHandler(onBack = toChoice)
            BabyProfileScreen(status, flow.today(), onBack = toChoice) { name, born -> flow.saveProfile(name, born) }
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
