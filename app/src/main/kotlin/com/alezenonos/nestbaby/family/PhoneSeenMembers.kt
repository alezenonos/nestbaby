package com.alezenonos.nestbaby.family

import android.content.Context
import androidx.core.content.edit

/** [SeenMembers] kept in the app's private settings on this phone. */
class PhoneSeenMembers(
    context: Context,
) : SeenMembers {
    private val settings = context.getSharedPreferences("seen_members", Context.MODE_PRIVATE)

    override fun seen(
        userId: String,
        familyId: String,
    ): Set<String>? = settings.getStringSet("$userId $familyId", null)

    override fun remember(
        userId: String,
        familyId: String,
        members: Set<String>,
    ) = settings.edit { putStringSet("$userId $familyId", members) }

    override fun clear() = settings.edit { clear() }
}
