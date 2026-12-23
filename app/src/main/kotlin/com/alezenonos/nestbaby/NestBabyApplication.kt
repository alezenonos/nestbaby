package com.alezenonos.nestbaby

import android.app.Application
import com.alezenonos.nestbaby.account.AccountFlow
import com.alezenonos.nestbaby.exporting.CopyFlow
import com.alezenonos.nestbaby.family.AccountDeletion
import com.alezenonos.nestbaby.family.BabyCorrection
import com.alezenonos.nestbaby.family.FamilyFlow
import com.alezenonos.nestbaby.family.InviteStatus
import com.alezenonos.nestbaby.family.JoinNotices
import com.alezenonos.nestbaby.family.MemberChanges
import com.alezenonos.nestbaby.family.PhoneSeenMembers
import com.alezenonos.nestbaby.family.forParents
import com.alezenonos.nestbaby.family.logContexts
import com.alezenonos.nestbaby.importing.ImportFlow
import com.alezenonos.nestbaby.logbook.CurveChoice
import com.alezenonos.nestbaby.logbook.DatabaseEntryStore
import com.alezenonos.nestbaby.logbook.DatabaseMemoryStore
import com.alezenonos.nestbaby.logbook.refusalMessage
import com.alezenonos.nestbaby.photos.FamilyPhotos
import com.alezenonos.nestbaby.photos.KeystoreSafe
import com.alezenonos.nestbaby.photos.PhonePictures
import com.alezenonos.nestbaby.photos.PhotoFiles
import com.alezenonos.nestbaby.photos.PhotoParts
import com.alezenonos.nestbaby.photos.SavedPhotosFlow
import com.alezenonos.nestbaby.reminders.AndroidAlarms
import com.alezenonos.nestbaby.reminders.PreferenceKeyValues
import com.alezenonos.nestbaby.reminders.ReminderPrefs
import com.alezenonos.nestbaby.reminders.ReminderScheduler
import com.alezenonos.nestbaby.sync.AuthState
import com.alezenonos.nestbaby.sync.BackendConfig
import com.alezenonos.nestbaby.sync.PendingUploads
import com.alezenonos.nestbaby.sync.backend.Backend
import com.alezenonos.nestbaby.sync.backend.BackendPhotos
import com.alezenonos.nestbaby.sync.backend.PowerSyncEntryTable
import com.alezenonos.nestbaby.sync.backend.PowerSyncImportTable
import com.alezenonos.nestbaby.sync.backend.PowerSyncMemoryTable
import com.alezenonos.nestbaby.sync.backend.PowerSyncPhotoTable
import com.alezenonos.nestbaby.sync.deliveredOnce
import com.alezenonos.nestbaby.ui.Flows
import com.alezenonos.nestbaby.ui.Leaving
import com.alezenonos.nestbaby.ui.Logging
import com.alezenonos.nestbaby.ui.ParentTools
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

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
            ?.let { config ->
                Backend(this, config, onCleared = photoFiles::clear).also {
                    it.start(scope)
                    followForReminders(it)
                    followForPhotos(it)
                }
            }
    }

    /** The phone's copies of the family's photos, encrypted, kept apart from the synced database. */
    private val photoFiles: PhotoFiles by lazy { PhotoFiles(File(filesDir, "photos")) }

    /** This phone's reminder settings and what it has shown, kept apart from the family's data. */
    private val reminderPrefs: ReminderPrefs by lazy {
        ReminderPrefs(PreferenceKeyValues(getSharedPreferences("reminders", MODE_PRIVATE)))
    }

    /** This phone's reminder alarm, kept in step with its entries, its settings and its last sync. */
    val reminders: ReminderScheduler by lazy {
        ReminderScheduler(reminderPrefs, AndroidAlarms(this), LocalDateTime::now)
    }

    /**
     * Keeps the reminders told of each finished sync, for the offline line, and forgets this phone's
     * reminders when the parent signs out. Not in [reminders] itself: an alarm that rings while the app
     * is closed must not start the backend.
     */
    private fun followForReminders(backend: Backend) {
        // On the main thread, like the alarm and the screens, so a sign-out cannot interleave with an update.
        scope.launch(Dispatchers.Main) { backend.lastSyncedAt.collect { reminders.synced(it) } }
        scope.launch(Dispatchers.Main) {
            backend.authState.filter { it == AuthState.SignedOut }.collect { reminders.clear() }
        }
    }

    /** Removes the photos from a phone whose parent was removed from the family while still signed in. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun followForPhotos(backend: Backend) {
        scope.launch {
            backend.authState
                .flatMapLatest { if (it is AuthState.SignedIn) backend.inFamily(it.userId) else emptyFlow() }
                .filter { it == false }
                .collect { photoFiles.clear() }
        }
    }

    /** The family's photos on their memories; null without a [backend]. */
    private val photos: FamilyPhotos? by lazy {
        backend?.let {
            FamilyPhotos(
                PhotoParts(
                    PowerSyncPhotoTable(it.database),
                    BackendPhotos(it.client),
                    photoFiles,
                    KeystoreSafe(),
                    PhonePictures(contentResolver),
                ),
                logContexts(it.authState, it::familyView).forParents(),
                scope,
            )
        }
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
     * The signed-in family's entries and memories, kept in the synced database, and the messages about
     * changes the server refused; null without a [backend].
     */
    private val logging: Logging? by lazy {
        backend?.let {
            val contexts = logContexts(it.authState, it::familyView)
            val table = PowerSyncEntryTable(it.database)
            val memories = PowerSyncMemoryTable(it.database)
            val store = DatabaseEntryStore(table, contexts, scope, zoneChanges = timeZoneChanges())
            scope.launch(Dispatchers.Main) { reminders.follow(store.book) }
            Logging(
                store,
                // Once each: the backend replays its recent refusals to every new listener.
                merge(
                    it.rejectedChanges.events
                        .mapNotNull(::refusalMessage)
                        .deliveredOnce(scope),
                    photos?.problems ?: emptyFlow(),
                ),
                reminders,
                it.syncLabel.stateIn(scope, SharingStarted.Eagerly, null),
                memories = DatabaseMemoryStore(memories, contexts, scope),
                parents =
                    ParentTools(
                        ImportFlow(PowerSyncImportTable(it.database), contexts, scope),
                        CurveChoice(contexts, scope) { child, sex ->
                            it.database.execute("UPDATE child SET sex = ? WHERE id = ?", listOf(sex, child))
                        },
                        CopyFlow(table, memories, photos, contexts, scope),
                        BabyCorrection(contexts, scope, LocalDate::now) { child, name, born ->
                            it.database.execute(
                                "UPDATE child SET name = COALESCE(?, name), birth_date = COALESCE(?, birth_date) " +
                                    "WHERE id = ?",
                                listOf(name, born?.toString(), child),
                            )
                        },
                        photos,
                        photos?.let { store -> SavedPhotosFlow(memories, store, contexts, scope) },
                    ),
            )
        }
    }

    /** What the signed-in app's screens work over; null without a [backend]. */
    val flows: Flows? by lazy {
        val backend = backend ?: return@lazy null
        val service = backend.family
        val account = accountFlow ?: return@lazy null
        val family = familyFlow ?: return@lazy null
        val entries = logging ?: return@lazy null
        val joins = JoinNotices(PhoneSeenMembers(this))
        // A photo is not safe with its record alone: its files upload after it.
        val pending = PendingUploads { backend.pendingCount() + (photos?.waitingCount() ?: 0) }
        val leaving =
            Leaving(
                MemberChanges(service, pending, scope),
                AccountDeletion(pending, scope, backend.accounts::deleteAccount),
                pending,
            )
        Flows(account, family, entries, InviteStatus(service, scope), joins, leaving)
    }
}
