package com.alezenonos.nestbaby.ui

import com.alezenonos.nestbaby.family.FamilyView

/**
 * The signed-in parent's real family, and what the Family tab can do for them. [reminders] sums up this
 * phone's reminders; [onReminders] opens their screen.
 */
class FamilyTab(
    val view: FamilyView,
    val invites: Invites,
    val onSignOut: () -> Unit,
    val reminders: String = "Off",
    val onReminders: () -> Unit = {},
)

/** What the owner can do about invites: open the screen for the other parent or for a guest. */
class Invites(
    val onParent: () -> Unit,
    val onGuest: () -> Unit,
    /** The owner's invite code that still works, when there is one. */
    val live: LiveInvite? = null,
)

/** A working invite code: its [line] ("… ends in 2 days"), a [message] when cancelling failed. */
class LiveInvite(
    val line: String,
    val message: String?,
    val onCancel: () -> Unit,
)
