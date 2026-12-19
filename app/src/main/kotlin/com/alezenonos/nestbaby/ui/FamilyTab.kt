package com.alezenonos.nestbaby.ui

import com.alezenonos.nestbaby.family.FamilyView

/** The signed-in parent's real family, and what the Family tab can do for them. */
class FamilyTab(
    val view: FamilyView,
    val onInvite: () -> Unit,
    val onSignOut: () -> Unit,
    /** The owner's invite code that still works, when there is one. */
    val invite: LiveInvite? = null,
)

/** A working invite code: its [line] ("… ends in 2 days"), a [message] when cancelling failed. */
class LiveInvite(
    val line: String,
    val message: String?,
    val onCancel: () -> Unit,
)
