package com.alezenonos.nestbaby.ui

import com.alezenonos.nestbaby.family.FamilyView

/**
 * The signed-in parent's real family, and what the Family tab can do for them. [reminders] sums up this
 * phone's reminders; [onReminders] opens their screen.
 */
class FamilyTab(
    val view: FamilyView,
    val onInvite: () -> Unit,
    val onSignOut: () -> Unit,
    val reminders: String = "Off",
    val onReminders: () -> Unit = {},
)
