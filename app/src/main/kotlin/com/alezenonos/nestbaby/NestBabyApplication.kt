package com.alezenonos.nestbaby

import android.app.Application
import com.alezenonos.nestbaby.account.AccountFlow
import com.alezenonos.nestbaby.family.FamilyFlow
import com.alezenonos.nestbaby.family.InviteStatus
import com.alezenonos.nestbaby.family.JoinNotices
import com.alezenonos.nestbaby.family.PhoneSeenMembers
import com.alezenonos.nestbaby.family.logContexts
import com.alezenonos.nestbaby.logbook.DatabaseEntryStore
import com.alezenonos.nestbaby.logbook.refusalMessage
import com.alezenonos.nestbaby.sync.BackendConfig
import com.alezenonos.nestbaby.sync.backend.Backend
import com.alezenonos.nestbaby.sync.backend.PowerSyncEntryTable
import com.alezenonos.nestbaby.sync.deliveredOnce
import com.alezenonos.nestbaby.ui.Flows
import com.alezenonos.nestbaby.ui.Logging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.mapNotNull
import java.time.LocalDate

/**
 * Holds what must outlive a screen rotation: the backend connection, the account and family screens'
 * state and the family's entries.
 */
class NestBabyApplication : Application() {
    private val scope = CoroutineScope(SupervisorJob())

    /** The backend, connected and syncing; null in a build without backend settings. */
    val backend: Backend? by lazy {
        BackendConfig
            .from(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY, BuildConfig.POWERSYNC_URL)
            ?.let { config -> Backend(this, config).also { it.start(scope) } }
    }

    /** The signed-out screens' state; null without a [backend]. */
    private val accountFlow: AccountFlow? by lazy {
        backend?.let { AccountFlow(it.accounts, scope, System::currentTimeMillis) }
    }

    /** The state of the baby profile, invite and join screens; null without a [backend]. */
    private val familyFlow: FamilyFlow? by lazy {
        backend?.let { FamilyFlow(it.family, scope, LocalDate::now) }
    }

    /**
     * The signed-in family's entries, kept in the synced database, and the messages about changes the
     * server refused; null without a [backend].
     */
    private val logging: Logging? by lazy {
        backend?.let {
            Logging(
                DatabaseEntryStore(PowerSyncEntryTable(it.database), logContexts(it.authState, it::familyView), scope),
                // Once each: the backend replays its recent refusals to every new listener.
                it.rejectedChanges.events
                    .mapNotNull(::refusalMessage)
                    .deliveredOnce(scope),
            )
        }
    }

    /** What the signed-in app's screens work over; null without a [backend]. */
    val flows: Flows? by lazy {
        val service = backend?.family ?: return@lazy null
        val account = accountFlow ?: return@lazy null
        val family = familyFlow ?: return@lazy null
        val entries = logging ?: return@lazy null
        Flows(account, family, entries, InviteStatus(service, scope), JoinNotices(PhoneSeenMembers(this)))
    }
}
