package com.alezenonos.nestbaby.ui

import com.alezenonos.nestbaby.family.FamilyView

/** The signed-in parent's real family, and what the Family tab can do for them. */
class FamilyTab(
    val view: FamilyView,
    val onInvite: () -> Unit,
    val onSignOut: () -> Unit,
)
