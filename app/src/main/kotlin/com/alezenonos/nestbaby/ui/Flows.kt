package com.alezenonos.nestbaby.ui

import com.alezenonos.nestbaby.account.AccountFlow
import com.alezenonos.nestbaby.family.FamilyFlow

/** The signed-out screens' state, the family screens' state and the family's saved entries; all outlive a rotation. */
class Flows(
    val account: AccountFlow,
    val family: FamilyFlow,
    val logging: Logging,
)
