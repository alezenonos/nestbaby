package com.alezenonos.nestbaby.ui

import com.alezenonos.nestbaby.account.AccountFlow
import com.alezenonos.nestbaby.family.AccountDeletion
import com.alezenonos.nestbaby.family.FamilyFlow
import com.alezenonos.nestbaby.family.InviteStatus
import com.alezenonos.nestbaby.family.JoinNotices
import com.alezenonos.nestbaby.family.MemberChanges

/**
 * The signed-out screens' state, the family screens' state, the family's saved entries, the owner's
 * invite, the notices about people joining, and what takes someone out of the family; all outlive a
 * rotation.
 */
class Flows(
    val account: AccountFlow,
    val family: FamilyFlow,
    val logging: Logging,
    val invite: InviteStatus,
    val joins: JoinNotices,
    val leaving: Leaving,
)

/** What takes someone out of the family: removing a member or leaving, and deleting the account. */
class Leaving(
    val members: MemberChanges,
    val deletion: AccountDeletion,
)
