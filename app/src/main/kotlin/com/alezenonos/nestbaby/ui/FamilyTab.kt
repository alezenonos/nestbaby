package com.alezenonos.nestbaby.ui

import androidx.compose.runtime.Composable
import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.family.NameChangeState
import com.alezenonos.nestbaby.logbook.FestiveSwitches
import com.alezenonos.nestbaby.logbook.profileSummary
import com.alezenonos.nestbaby.ui.exporting.CopyRow
import com.alezenonos.nestbaby.ui.family.healthItems
import com.alezenonos.nestbaby.ui.night.nightLink
import java.time.LocalDate

/**
 * The signed-in parent's real family, and what the Family tab can do for them. [reminders] sums up this
 * phone's reminders; [open] opens the screens behind its rows.
 */
class FamilyTab(
    val view: FamilyView,
    val invites: Invites,
    val onSignOut: () -> Unit,
    val reminders: String = "Off",
    val open: Openers = Openers(),
    val membership: Membership = Membership(),
)

/**
 * Opens the Reminders screen, bringing in history, saving a copy, the question before deleting the account, or
 * what is kept about the [baby]. [copies] says which photos are in no saved copy.
 */
class Openers(
    val onReminders: () -> Unit = {},
    val onImport: () -> Unit = {},
    val onCopy: () -> Unit = {},
    val onDeleteAccount: () -> Unit = {},
    val baby: BabyLinks = BabyLinks(),
    val copies: CopyNews = CopyNews(),
)

/**
 * The photos in no saved copy: how many ([missing]), and whether the Memories tab may say so on a day
 * ([mayRemind]); [onLater] hides that for a week.
 */
class CopyNews(
    val missing: Int = 0,
    val mayRemind: (LocalDate) -> Boolean = { false },
    val onLater: () -> Unit = {},
)

/**
 * What the Family tab's rows about the baby do: correct the profile, open its [health] profile, and change which
 * [festive] touches are suggested; null hides those. [night] opens the night plan.
 */
class BabyLinks(
    val onCorrect: () -> Unit = {},
    val health: HealthLink = HealthLink(),
    val festive: FestiveSwitches? = null,
    val night: NightLink = NightLink(),
)

/** The row that opens the baby's health profile, with how much is in it. */
class HealthLink(
    val summary: String = "Allergies and conditions",
    val onOpen: () -> Unit = {},
)

/** The row that opens the night plan, with who is on. */
class NightLink(
    val summary: String = "Who gets up, and what to do first",
    val onOpen: () -> Unit = {},
)

/**
 * Ending a membership: the owner removes the member with a user id, a parent or guest leaves, or the
 * owner deletes a family that is still empty ([onDelete], null when they cannot).
 * [message] is the line after one failed; [busy] while the server is asked. [naming] is the member's own name.
 */
class Membership(
    val onRemove: (userId: String) -> Unit = {},
    val onLeave: () -> Unit = {},
    val message: String? = null,
    val busy: Boolean = false,
    val onDelete: (() -> Unit)? = null,
    val naming: Naming = Naming(),
)

/** The signed-in member changing their own name: whether the dialog is open, and what it can do. */
class Naming(
    val state: NameChangeState = NameChangeState(),
    val onEdit: () -> Unit = {},
    val onSave: (name: String) -> Unit = {},
    val onCancel: () -> Unit = {},
)

/** What the owner can do about invites: open the screen for the other parent or for a guest. */
class Invites(
    val onParent: () -> Unit,
    val onGuest: () -> Unit,
    /** The owner's invite code that still works, when there is one. */
    val live: LiveInvite? = null,
)

/** A working invite code: its [line] ("… ends in 72 hours"), a [message] when cancelling failed. */
class LiveInvite(
    val line: String,
    val message: String?,
    val onCancel: () -> Unit,
)

/** The rows about the baby that only parents have (guest accounts design). */
@Composable
internal fun ParentRows(family: FamilyTab?) {
    val links = family?.open?.baby
    val health = links?.health ?: HealthLink()
    Setting("Health profile", health.summary, onClick = health.onOpen.takeIf { family != null })
    val night = links?.night ?: NightLink()
    Setting("Night plan", night.summary, onClick = night.onOpen.takeIf { family != null })
    val source = "From another baby app's file, or a saved copy"
    Setting("Bring in your history", source, onClick = family?.open?.onImport)
    CopyRow(family?.open)
}

/** What the rows about the baby do for a parent of [view]'s family. */
@Composable
internal fun babyLinks(
    tools: ParentTools?,
    view: FamilyView,
    onCorrect: () -> Unit,
    onHealth: () -> Unit,
    onNight: () -> Unit,
) = BabyLinks(
    onCorrect = onCorrect,
    health = HealthLink(healthItems(tools).profileSummary(), onHealth),
    festive = tools?.baby?.festive,
    night = nightLink(tools, view, onNight),
)
