package com.alezenonos.nestbaby.ui

import com.alezenonos.nestbaby.account.AccountFlow
import com.alezenonos.nestbaby.family.AccountDeletion
import com.alezenonos.nestbaby.family.FamilyFlow
import com.alezenonos.nestbaby.family.InviteStatus
import com.alezenonos.nestbaby.family.JoinNotices
import com.alezenonos.nestbaby.family.MemberChanges
import com.alezenonos.nestbaby.importing.SetupImport
import com.alezenonos.nestbaby.sync.PendingUploads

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
) {
    /** Starts a family from another app's file; null when there is nothing to import into. */
    val setup: SetupImport? = logging.parents?.let { SetupImport(family, it.imports) }
}

/**
 * What takes someone out of the family: removing a member or leaving, and deleting the account. [changes] are
 * what this phone has not uploaded and [photos] those on it, which signing out would lose.
 */
class Leaving(
    val members: MemberChanges,
    val deletion: AccountDeletion,
    val changes: PendingUploads,
    val photos: PendingUploads,
)
