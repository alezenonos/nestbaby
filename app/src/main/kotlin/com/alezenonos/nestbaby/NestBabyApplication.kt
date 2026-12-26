package com.alezenonos.nestbaby

import android.app.Application
import android.os.Build
import com.alezenonos.nestbaby.account.AccountFlow
import com.alezenonos.nestbaby.exporting.CopyFlow
import com.alezenonos.nestbaby.exporting.CopyRecord
import com.alezenonos.nestbaby.exporting.LogTables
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
import com.alezenonos.nestbaby.logbook.DueDate
import com.alezenonos.nestbaby.logbook.FestiveSettings
import com.alezenonos.nestbaby.logbook.HealthProfile
import com.alezenonos.nestbaby.logbook.PhoneSaves
import com.alezenonos.nestbaby.logbook.refusalMessage
import com.alezenonos.nestbaby.look.ScreenPrefs
import com.alezenonos.nestbaby.night.NightPlans
import com.alezenonos.nestbaby.night.offTurns
import com.alezenonos.nestbaby.photos.CameraPhotos
import com.alezenonos.nestbaby.photos.FamilyPhotos
import com.alezenonos.nestbaby.photos.KeystoreSafe
import com.alezenonos.nestbaby.photos.OldPhotos
import com.alezenonos.nestbaby.photos.PhonePictures
import com.alezenonos.nestbaby.photos.PhotoFiles
import com.alezenonos.nestbaby.photos.PhotoParts
import com.alezenonos.nestbaby.photos.PhotosOwner
import com.alezenonos.nestbaby.photos.SavedPhotosFlow
import com.alezenonos.nestbaby.photos.openCopies
import com.alezenonos.nestbaby.quicklog.SheetKinds
import com.alezenonos.nestbaby.reminders.AndroidAlarms
import com.alezenonos.nestbaby.reminders.PreferenceKeyValues
import com.alezenonos.nestbaby.reminders.ReminderPrefs
import com.alezenonos.nestbaby.reminders.ReminderScheduler
import com.alezenonos.nestbaby.reminders.ReminderSwitch
import com.alezenonos.nestbaby.reminders.isOn
import com.alezenonos.nestbaby.reports.CountedEntries
import com.alezenonos.nestbaby.reports.CountedMemories
import com.alezenonos.nestbaby.reports.HandledFailures
import com.alezenonos.nestbaby.reports.PhoneFacts
import com.alezenonos.nestbaby.reports.REPORTS_URL
import com.alezenonos.nestbaby.reports.ReportQueue
import com.alezenonos.nestbaby.reports.ReportSender
import com.alezenonos.nestbaby.reports.ReportWriter
import com.alezenonos.nestbaby.reports.Reports
import com.alezenonos.nestbaby.reports.parents
import com.alezenonos.nestbaby.reports.post
import com.alezenonos.nestbaby.sync.AuthState
import com.alezenonos.nestbaby.sync.BackendConfig
import com.alezenonos.nestbaby.sync.PendingUploads
import com.alezenonos.nestbaby.sync.backend.Backend
import com.alezenonos.nestbaby.sync.backend.BackendPhotos
import com.alezenonos.nestbaby.sync.backend.GoogleSheet
import com.alezenonos.nestbaby.sync.backend.PowerSyncEntryTable
import com.alezenonos.nestbaby.sync.backend.PowerSyncFestiveTable
import com.alezenonos.nestbaby.sync.backend.PowerSyncHealthTable
import com.alezenonos.nestbaby.sync.backend.PowerSyncImportTable
import com.alezenonos.nestbaby.sync.backend.PowerSyncMemoryTable
import com.alezenonos.nestbaby.sync.backend.PowerSyncNightTable
import com.alezenonos.nestbaby.sync.backend.PowerSyncPhotoTable
import com.alezenonos.nestbaby.sync.deliveredOnce
import com.alezenonos.nestbaby.ui.BabyTools
import com.alezenonos.nestbaby.ui.Flows
import com.alezenonos.nestbaby.ui.Leaving
import com.alezenonos.nestbaby.ui.Logging
import com.alezenonos.nestbaby.ui.ParentTools
import com.alezenonos.nestbaby.ui.PhoneSettings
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
import java.time.Instant
import java.time.LocalDate

/**
 * Holds what must outlive a screen rotation: the backend connection, the account and family screens'
 * state and the family's entries.
 */
class NestBabyApplication : Application() {
    /** What this phone could not save, over every store below: they all save on [scope]. */
    private val saves = PhoneSaves()
    private val scope = CoroutineScope(SupervisorJob() + saves)

    /** The backend, connected and syncing; null in a build without backend settings. */
    val backend: Backend? by lazy {
        BackendConfig
            .from(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY, BuildConfig.POWERSYNC_URL)
            ?.let { config ->
                Backend(this, config, onLeaving = ::someoneLeft, onCleared = photosOwner::phoneCleared).also {
                    it.start(scope)
                    followForReminders(it)
                    followForRemoval(it)
                    followForReports(it)
                }
            }
    }

    /** The phone's sheet for choosing a Google account; null in a build without a client ID. */
    val google: GoogleSheet? by lazy {
        BuildConfig.GOOGLE_WEB_CLIENT_ID.takeIf { it.isNotEmpty() }?.let { GoogleSheet(it, scope) }
    }

    /** The person signed out or deleted their account: nothing of theirs stays chosen on this phone. */
    private fun someoneLeft() {
        photosOwner.letGo()
        google?.forget(this)
    }

    /** The phone's copies of the family's photos, encrypted, kept apart from the synced database. */
    private val photoFiles: PhotoFiles by lazy {
        val folder = File(filesDir, "photos")
        PhotoFiles(folder, onCleared = { copyRecord.clear() })
    }

    private val photosOwner: PhotosOwner by lazy { PhotosOwner(File(filesDir, "photos-owner"), photoFiles) }

    /** This phone's reminder settings and what it has shown, kept apart from the family's data. */
    private val reminderPrefs: ReminderPrefs by lazy {
        ReminderPrefs(PreferenceKeyValues(getSharedPreferences("reminders", MODE_PRIVATE)))
    }

    /** This phone's reminder alarm, kept in step with its entries, its settings and its last sync. */
    val reminders: ReminderScheduler by lazy {
        ReminderScheduler(reminderPrefs, AndroidAlarms(this), Instant::now)
    }

    /** What this phone's + sheet leaves out, kept apart from the family's data. */
    private val sheetKinds: SheetKinds by lazy {
        SheetKinds(PreferenceKeyValues(getSharedPreferences("sheet", MODE_PRIVATE)))
    }

    /** Which photos are in a saved copy, known for as long as the photos themselves are on this phone. */
    private val copyRecord: CopyRecord by lazy {
        CopyRecord(PreferenceKeyValues(getSharedPreferences("copies", MODE_PRIVATE)))
    }

    /** This phone's answer to whether old nappy photos can go. */
    private val oldPhotos: OldPhotos by lazy {
        OldPhotos(PreferenceKeyValues(getSharedPreferences("old_photos", MODE_PRIVATE)))
    }

    /** Photos the phone's camera took for the app, until they are saved. */
    private val cameraPhotos: CameraPhotos by lazy { CameraPhotos(this) }

    /** Whether this phone's screens are dark. Kept at sign-out: it says nothing about the family. */
    val screen: ScreenPrefs by lazy { ScreenPrefs(PreferenceKeyValues(getSharedPreferences("screen", MODE_PRIVATE))) }

    /**
     * Keeps the reminders told of each finished sync, for the offline line, and forgets this phone's
     * reminders, + sheet choices, unsaved changes and what it kept for nappy photos when the parent signs out. Not
     * in [reminders] itself: an alarm that rings while the app is closed must not start the backend.
     */
    private fun followForReminders(backend: Backend) {
        // On the main thread, like the alarm and the screens, so a sign-out cannot interleave with an update.
        scope.launch(Dispatchers.Main) { backend.lastSyncedAt.collect { reminders.synced(it) } }
        scope.launch(Dispatchers.Main) {
            backend.authState.filter { it == AuthState.SignedOut }.collect {
                reminders.clear()
                sheetKinds.clear()
                oldPhotos.clear()
                cameraPhotos.clear()
                saves.forget()
            }
        }
    }

    /**
     * Removes the photos, the unsaved changes and what the reports kept from a phone whose parent left the family
     * or was removed from it while still signed in.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun followForRemoval(backend: Backend) {
        scope.launch {
            backend.authState
                .flatMapLatest { if (it is AuthState.SignedIn) backend.inFamily(it.userId) else emptyFlow() }
                .filter { it == false }
                .collect {
                    photoFiles.clear()
                    saves.forget()
                    reports?.forget()
                }
        }
    }

    private val reportQueue: ReportQueue by lazy { ReportQueue(File(filesDir, "reports")) }

    /** This phone's crash reports and usage summaries, off until its parent agrees; null in a build without a key. */
    val reports: Reports? by lazy {
        BuildConfig.REPORTS_KEY.takeIf { it.isNotEmpty() }?.let { key ->
            val phone = PhoneFacts(BuildConfig.VERSION_NAME, Build.VERSION.RELEASE, Build.MANUFACTURER, Build.MODEL)
            Reports(
                PreferenceKeyValues(getSharedPreferences("reports", MODE_PRIVATE)),
                reportQueue,
                ReportWriter(key, phone),
                remindersOn = {
                    ReminderSwitch.entries.any { it.notifies && reminderPrefs.settings.value.isOn(it) }
                },
            )
        }
    }

    private val reportSender: ReportSender by lazy { ReportSender(reportQueue) { post(REPORTS_URL, it) } }

    override fun onCreate() {
        super.onCreate()
        scope.launch { cameraPhotos.tidy() }
        // What was being taken out of a saved copy when the app was stopped: photos that are not encrypted.
        openCopies(cacheDir).deleteRecursively()
        val reports = reports ?: return
        HandledFailures.listener = reports::failed
        val phonesOwn = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            // Whatever happens to the report, the phone still closes the app as it would without it.
            try {
                reports.crashed(error)
            } finally {
                phonesOwn?.uncaughtException(thread, error)
            }
        }
    }

    /** The app came to the front: counts the day and sends what waits, if the parent agreed. */
    fun cameToFront() {
        val reports = reports ?: return
        reports.opened()
        scope.launch { reportSender.send(reports::sent) }
    }

    /** Tells the reports who is signed in and what the server refused, and forgets them at sign-out. */
    private fun followForReports(backend: Backend) {
        val reports = reports ?: return
        scope.launch { backend.authState.filter { it == AuthState.SignedOut }.collect { reports.forget() } }
        scope.launch {
            logContexts(backend.authState, backend::familyView)
                .parents()
                .collect { isParent ->
                    reports.signedIn(isParent)
                    reportSender.send(reports::sent)
                }
        }
        scope.launch { backend.rejectedChanges.events.collect { reports.refused(it.errorCode) } }
    }

    /** The family's photos on their memories and nappies; null without a [backend]. */
    private val photos: FamilyPhotos? by lazy {
        backend?.let {
            FamilyPhotos(
                PhotoParts(
                    PowerSyncPhotoTable(it.database),
                    BackendPhotos(it.client),
                    photoFiles,
                    KeystoreSafe(),
                    PhonePictures(contentResolver, camera = cameraPhotos.authority),
                    photosOwner,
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
            val health = PowerSyncHealthTable(it.database)
            val store = DatabaseEntryStore(table, contexts, scope, zoneChanges = timeZoneChanges())
            scope.launch(Dispatchers.Main) { reminders.follow(store.book) }
            val nights = PowerSyncNightTable(it.database)
            scope.launch(Dispatchers.Main) { offTurns(nights, contexts).collect(reminders::offTurns) }
            val memoryStore = DatabaseMemoryStore(memories, contexts, scope)
            Logging(
                reports?.let { counting -> CountedEntries(store, counting) } ?: store,
                // Once each: the backend replays its recent refusals to every new listener.
                merge(
                    it.rejectedChanges.events
                        .mapNotNull(::refusalMessage)
                        .deliveredOnce(scope),
                    photos?.problems ?: emptyFlow(),
                ),
                PhoneSettings(reminders, sheetKinds, saves, oldPhotos),
                it.syncNews.stateIn(scope, SharingStarted.Eagerly, null),
                memories = reports?.let { counting -> CountedMemories(memoryStore, counting) } ?: memoryStore,
                parents =
                    ParentTools(
                        ImportFlow(PowerSyncImportTable(it.database), contexts, scope),
                        CopyFlow(LogTables(table, memories, health), photos, contexts, scope, copyRecord),
                        BabyTools(
                            CurveChoice(contexts, scope) { child, sex ->
                                it.database.execute("UPDATE child SET sex = ? WHERE id = ?", listOf(sex, child))
                            },
                            BabyCorrection(contexts, scope, LocalDate::now) { child, name, born ->
                                it.database.execute(
                                    "UPDATE child SET name = COALESCE(?, name), " +
                                        "birth_date = COALESCE(?, birth_date) WHERE id = ?",
                                    listOf(name, born?.toString(), child),
                                )
                            },
                            HealthProfile(health, contexts, scope),
                            DueDate(contexts, scope) { child, due ->
                                it.database.execute("UPDATE child SET due_date = ? WHERE id = ?", listOf(due, child))
                            },
                            FestiveSettings(contexts, scope, PowerSyncFestiveTable(it.database)),
                            it.lastSyncedAt.stateIn(scope, SharingStarted.Eagerly, null),
                        ),
                        photos,
                        photos?.let { store -> SavedPhotosFlow(memories, store, contexts, scope) },
                        NightPlans(nights, contexts.forParents(), scope),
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
        // Changes still on their way into the phone's database wait to upload too, so they are let in first.
        // A photo is not safe with its record alone: its files upload after it.
        val pending = PendingUploads { saves.settled() + backend.pendingCount() + (photos?.waitingCount() ?: 0) }
        val leaving =
            Leaving(
                MemberChanges(service, pending, scope),
                AccountDeletion(pending, scope, { backend.googleOnly }, backend.accounts::deleteAccount),
                backend,
                PendingUploads { photos?.leavingCount() ?: 0 },
            )
        Flows(account, family, entries, InviteStatus(service, scope), joins, leaving)
    }
}
