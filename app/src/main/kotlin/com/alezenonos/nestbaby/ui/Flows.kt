package com.alezenonos.nestbaby.ui

import com.alezenonos.nestbaby.account.AccountFlow
import com.alezenonos.nestbaby.family.FamilyFlow
import com.alezenonos.nestbaby.family.InviteStatus
import com.alezenonos.nestbaby.family.JoinNotices

/**
 * The signed-out screens' state, the family screens' state, the family's saved entries, the owner's
 * invite and the notices about parents joining; all outlive a rotation.
 */
class Flows(
    val account: AccountFlow,
    val family: FamilyFlow,
    val logging: Logging,
    val invite: InviteStatus,
    val joins: JoinNotices,
)
