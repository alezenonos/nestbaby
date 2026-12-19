package com.alezenonos.nestbaby

import android.app.Application
import com.alezenonos.nestbaby.account.AccountFlow
import com.alezenonos.nestbaby.family.FamilyFlow
import com.alezenonos.nestbaby.sync.BackendConfig
import com.alezenonos.nestbaby.sync.backend.Backend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import java.time.LocalDate

/** Holds what must outlive a screen rotation: the backend connection and the account and family screens' state. */
class NestBabyApplication : Application() {
    private val scope = CoroutineScope(SupervisorJob())

    /** The backend, connected and syncing; null in a build without backend settings. */
    val backend: Backend? by lazy {
        BackendConfig
            .from(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY, BuildConfig.POWERSYNC_URL)
            ?.let { config -> Backend(this, config).also { it.start(scope) } }
    }

    /** The signed-out screens' state; null without a [backend]. */
    val accountFlow: AccountFlow? by lazy {
        backend?.let { AccountFlow(it.accounts, scope, System::currentTimeMillis) }
    }

    /** The state of the baby profile, invite and join screens; null without a [backend]. */
    val familyFlow: FamilyFlow? by lazy {
        backend?.let { FamilyFlow(it.family, scope, LocalDate::now) }
    }
}
