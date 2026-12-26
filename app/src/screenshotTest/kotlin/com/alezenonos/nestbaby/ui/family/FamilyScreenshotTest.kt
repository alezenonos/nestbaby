package com.alezenonos.nestbaby.ui.family

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.alezenonos.nestbaby.family.DeletionState
import com.alezenonos.nestbaby.family.FamilyMember
import com.alezenonos.nestbaby.family.FamilyStep
import com.alezenonos.nestbaby.family.NameChangeState
import com.alezenonos.nestbaby.family.FoundBaby
import com.alezenonos.nestbaby.family.Relationship
import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.importing.NOT_AN_EXPORT
import com.alezenonos.nestbaby.logbook.Sex
import com.alezenonos.nestbaby.ui.CopyNews
import com.alezenonos.nestbaby.ui.FamilyScreen
import com.alezenonos.nestbaby.ui.FamilyTab
import com.alezenonos.nestbaby.ui.Invites
import com.alezenonos.nestbaby.ui.LiveInvite
import com.alezenonos.nestbaby.ui.Membership
import com.alezenonos.nestbaby.ui.Naming
import com.alezenonos.nestbaby.ui.Openers
import com.alezenonos.nestbaby.family.deletionQuestion
import com.alezenonos.nestbaby.ui.account.DeleteAccountDialog
import com.alezenonos.nestbaby.ui.account.FormStatus
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest
import java.time.LocalDate

private val quiet = FormStatus()

// A day in the past, so the picker's ring around the real current day never shows.
private val today = LocalDate.of(2026, 10, 20)
private val noActions = InviteActions({}, {}, {})

private val sam = FamilyMember("sam", "Sam", "parent", LocalDate.of(2026, 10, 17))
private val maria = FamilyMember("maria", "Maria", "guest", LocalDate.of(2026, 10, 18), "grandmother")

private fun tab(
    userId: String,
    live: LiveInvite? = null,
    others: List<FamilyMember> = listOf(sam),
    open: Openers = Openers(),
) = FamilyTab(view(userId, others), Invites({}, {}, live), {}, open = open)

private fun view(
    userId: String,
    others: List<FamilyMember> = listOf(sam),
) = FamilyView(
        userId = userId,
        familyId = "family",
        childId = "child",
        childName = "Mia",
        birthDate = LocalDate.of(2026, 10, 16),
        isOwner = userId == "alex",
        members = listOf(FamilyMember("alex", "Alex", "owner", LocalDate.of(2026, 10, 16))) + others,
    )

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun ChoiceScreenshot() = NestBabyTheme { ChoiceScreen(quiet, ChoiceActions()) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun ChoiceFileRefusedScreenshot() = NestBabyTheme { ChoiceScreen(FormStatus(NOT_AN_EXPORT), ChoiceActions()) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun BabyProfileFoundScreenshot() =
    NestBabyTheme {
        val mia = FoundBaby("Mia", LocalDate.of(2026, 10, 16), Sex.GIRL)
        BabyProfileScreen(quiet, today, ProfileActions(), found = mia)
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun BabyProfileScreenshot() = NestBabyTheme { BabyProfileScreen(quiet, today, ProfileActions()) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun BabyProfileNoDateScreenshot() =
    NestBabyTheme {
        BabyProfileScreen(FormStatus("Pick the birth date. It can't be in the future."), today, ProfileActions())
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun BabyProfilePickDateScreenshot() =
    NestBabyTheme { BabyProfileScreen(quiet, today, ProfileActions(), startPicking = true) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun JoinScreenshot() = NestBabyTheme { JoinScreen(quiet, {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun JoinWrongCodeScreenshot() =
    NestBabyTheme { JoinScreen(FormStatus("This code doesn't work. Ask for a new one."), {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun InviteFirstTimeScreenshot() =
    NestBabyTheme { InviteScreen(FamilyStep.Invite("family", code = null, firstTime = true), quiet, noActions) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun InviteWithCodeScreenshot() =
    NestBabyTheme { InviteScreen(FamilyStep.Invite("family", code = "ABCDEFGHJK", firstTime = true), quiet, noActions) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun SettlingScreenshot() = NestBabyTheme { SettlingScreen {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun FamilyTabOwnerScreenshot() = NestBabyTheme { FamilyScreen(tab("alex")) }

/** Save a copy design, "The reminder": the row says so for as long as photos are in no copy. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun FamilyTabPhotosNotCopiedScreenshot() =
    NestBabyTheme { FamilyScreen(tab("alex", open = Openers(copies = CopyNews(missing = 12)))) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun FamilyTabOneParentScreenshot() = NestBabyTheme { FamilyScreen(tab("alex", others = emptyList())) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1000)
@Composable
fun FamilyTabEmptyFamilyScreenshot() =
    NestBabyTheme {
        val empty = Membership(onDelete = {})
        FamilyScreen(FamilyTab(view("alex", emptyList()), Invites({}, {}), {}, membership = empty))
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun FamilyTabWithGuestScreenshot() = NestBabyTheme { FamilyScreen(tab("alex", others = listOf(sam, maria))) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun FamilyTabGuestScreenshot() =
    NestBabyTheme {
        // A guest's phone holds only their own membership.
        val guest = view("maria", others = emptyList()).copy(members = listOf(maria))
        FamilyScreen(FamilyTab(guest, Invites({}, {}), {}))
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun FamilyTabRemoveFailedScreenshot() =
    NestBabyTheme {
        val failed = Membership(message = "You need a connection for this. Check it and try again.")
        FamilyScreen(FamilyTab(view("alex", listOf(sam, maria)), Invites({}, {}), {}, membership = failed))
    }

private fun naming(message: String? = null) =
    Membership(naming = Naming(NameChangeState(editing = true, message = message)))

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun FamilyTabChangeNameScreenshot() =
    NestBabyTheme { FamilyScreen(FamilyTab(view("alex"), Invites({}, {}), {}, membership = naming())) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun FamilyTabChangeNameFailedScreenshot() =
    NestBabyTheme {
        val failed = naming("You need a connection for this. Check it and try again.")
        FamilyScreen(FamilyTab(view("alex"), Invites({}, {}), {}, membership = failed))
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun InviteGuestPickScreenshot() = NestBabyTheme { InviteGuestScreen({}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun InviteGuestWithCodeScreenshot() =
    NestBabyTheme {
        val invite = FamilyStep.Invite("family", "ABCDEFGHJK", firstTime = false, guest = true, Relationship.GRANDMOTHER)
        InviteScreen(invite, quiet, noActions)
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun InviteGuestTheyChooseScreenshot() =
    NestBabyTheme {
        InviteScreen(FamilyStep.Invite("family", code = null, firstTime = false, guest = true), quiet, noActions)
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun WhoAreYouScreenshot() = NestBabyTheme { WhoAreYouScreen(quiet, {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun FamilyTabParentScreenshot() = NestBabyTheme { FamilyScreen(tab("sam")) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun FamilyTabLiveInviteScreenshot() =
    NestBabyTheme {
        val line = "Invite code for a guest (grandmother) · ends in 72 hours"
        val invite = LiveInvite(line, message = null, onCancel = {})
        FamilyScreen(tab("alex", invite, others = emptyList()))
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun FamilyTabCancelFailedScreenshot() =
    NestBabyTheme {
        val message = "You need a connection for this. Check it and try again."
        val invite = LiveInvite("Invite code active · ends in under an hour", message, onCancel = {})
        FamilyScreen(tab("alex", invite))
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun DeleteAccountScreenshot() =
    NestBabyTheme { DeleteAccountDialog(deletionQuestion(view("alex")), DeletionState(), {}, {}, {}) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun DeleteAccountByGoogleScreenshot() =
    NestBabyTheme {
        val message = "That is a different Google account. Choose the one you use for NestBaby."
        val state = DeletionState(message = message, byGoogle = true)
        DeleteAccountDialog(deletionQuestion(view("alex")), state, {}, {}, {})
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun DeleteAccountAndLogScreenshot() =
    NestBabyTheme {
        val question = deletionQuestion(view("alex", listOf(maria)))
        DeleteAccountDialog(question, DeletionState(message = "That isn't your password."), {}, {}, {})
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 1100)
@Composable
fun FamilyTabWholeScreenshot() = NestBabyTheme { FamilyScreen(tab("alex")) }

/** Issue 103: a parent corrects the baby's name and birth date. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun BabyDialogScreenshot() =
    NestBabyTheme { BabyDialog("Mia", LocalDate.of(2026, 10, 16), LocalDate.of(2026, 12, 18), {}) { _, _ -> } }
