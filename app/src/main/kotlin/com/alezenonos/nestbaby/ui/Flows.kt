package com.alezenonos.nestbaby.ui

import com.alezenonos.nestbaby.account.AccountFlow
import com.alezenonos.nestbaby.family.FamilyFlow

/** The signed-out screens' state and the family screens' state; both outlive a rotation. */
class Flows(
    val account: AccountFlow,
    val family: FamilyFlow,
)
