package com.alezenonos.nestbaby.sync.backend

import android.content.Context
import com.alezenonos.nestbaby.account.AccountService
import com.alezenonos.nestbaby.account.familyAnswer
import com.alezenonos.nestbaby.family.ChildRow
import com.alezenonos.nestbaby.family.FamilyService
import com.alezenonos.nestbaby.family.FamilyView
import com.alezenonos.nestbaby.family.MemberRow
import com.alezenonos.nestbaby.family.familyView
import com.alezenonos.nestbaby.reminders.phoneTime
import com.alezenonos.nestbaby.sync.AuthState
import com.alezenonos.nestbaby.sync.BackendConfig
import com.alezenonos.nestbaby.sync.DailyLimit
import com.alezenonos.nestbaby.sync.PendingUploads
import com.alezenonos.nestbaby.sync.RejectedChanges
import com.alezenonos.nestbaby.sync.SessionEnder
import com.alezenonos.nestbaby.sync.SyncEngine
import com.alezenonos.nestbaby.sync.SyncLifecycle
import com.alezenonos.nestbaby.sync.SyncNews
import com.alezenonos.nestbaby.sync.heldChanges
import com.alezenonos.nestbaby.sync.syncLabel
import com.powersync.DatabaseDriverFactory
import com.powersync.PowerSyncDatabase
import com.powersync.connector.supabase.SupabaseAuthenticator
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * One phone's connection to the backend and the sync service: sign-in, the on-device database,
 * and the link between them. Screens read and write the on-device [database] only.
 *
 * @param databaseFile the on-device database's file name; tests give each simulated phone its own.
 * @param sessionManager where the signed-in session is kept; null keeps it in the app's settings.
 * @param onLeaving hears that the person chose to sign out or deleted their account, before the phone is cleared.
 * @param onCleared clears what the phone keeps outside the [database], each time the database is cleared.
 */
class Backend(
    context: Context,
    config: BackendConfig,
    databaseFile: String = "nestbaby.db",
    sessionManager: SessionManager? = null,
    private val onLeaving: () -> Unit = {},
    onCleared: () -> Unit = {},
) : PendingUploads,
    SessionEnder {
    val client: SupabaseClient =
        createSupabaseClient(config.backendUrl, config.publishableKey) {
            install(Auth) { sessionManager?.let { this.sessionManager = it } }
            install(Postgrest)
            install(Storage)
        }

    val database: PowerSyncDatabase =
        PowerSyncDatabase(
            factory = DatabaseDriverFactory(context),
            schema = localSchema,
            dbFilename = databaseFile,
        )

    /** Creating an account, confirming its email, signing in and resetting a password. */
    val accounts: AccountService = BackendAccounts(client, onLeaving)

    /** Creating a family, inviting the other parent and joining with a code. */
    val family: FamilyService = BackendFamily(client)

    /** Changes the backend refused; the screens tell the parent about them. */
    val rejectedChanges = RejectedChanges()

    /** The daily limit that holds this phone's changes back, if one does. */
    private val reachedLimit = MutableStateFlow<DailyLimit?>(null)

    private val engine =
        object : SyncEngine {
            private val authenticator = SupabaseAuthenticator(client)
            private val uploader = ReportingUploader(client, rejectedChanges, reachedLimit)

            override suspend fun connect() {
                database.connect(endpoint = config.syncUrl, authenticator = authenticator, uploader = uploader)
            }

            override suspend fun disconnectAndClear() {
                database.disconnectAndClear()
                reachedLimit.value = null
                onCleared()
            }
        }

    /** Who is signed in on this phone. */
    val authState: Flow<AuthState> =
        client.auth.sessionStatus.map { status ->
            when (status) {
                is SessionStatus.Authenticated -> {
                    status.session.user
                        ?.id
                        ?.let { AuthState.SignedIn(it) } ?: AuthState.Unknown
                }

                is SessionStatus.NotAuthenticated -> {
                    AuthState.SignedOut
                }

                // Still loading, or a refresh failed while offline: keep the current state.
                else -> {
                    AuthState.Unknown
                }
            }
        }

    /** When this phone last finished a sync, on its own clock; null until the first one. */
    val lastSyncedAt: Flow<LocalDateTime?> =
        database.currentStatus
            .asFlow()
            .map { status -> status.lastSyncedAt?.let { phoneTime(it.toEpochMilliseconds(), ZoneId.systemDefault()) } }
            .distinctUntilChanged()

    /** How many changes are still on this phone only. */
    private val waitingChanges: Flow<Int> =
        database.watch("SELECT count(*) FROM ps_crud") { cursor -> cursor.getLong(0) ?: 0 }.map { it.sum().toInt() }

    /** What Today says about sync: the service's status, the changes still on this phone and any daily limit. */
    val syncNews: Flow<SyncNews> =
        combine(database.currentStatus.asFlow(), waitingChanges, reachedLimit) { status, waiting, limit ->
            val held = heldChanges(limit, waiting)
            val label =
                syncLabel(
                    connected = status.connected,
                    busy = status.uploading || status.downloading,
                    hasSynced = status.hasSynced == true,
                    waitingChanges = waiting,
                    limited = held != null,
                )
            SyncNews(label, held)
        }.distinctUntilChanged()

    /** Whether [userId] belongs to a family, from the phone's copy; null until that is known. */
    fun inFamily(userId: String): Flow<Boolean?> {
        val synced = database.currentStatus.asFlow().map { it.hasSynced == true }
        val memberships =
            database.watch("SELECT count(*) FROM family_member WHERE user_id = ?", listOf(userId)) { cursor ->
                cursor.getLong(0) ?: 0
            }
        return combine(memberships, synced) { counts, isSynced ->
            familyAnswer(hasMembership = counts.sum() > 0, synced = isSynced)
        }.distinctUntilChanged()
    }

    /** [userId]'s family, its baby and its parents, from the phone's copy; null until they are there. */
    fun familyView(userId: String): Flow<FamilyView?> {
        val members =
            database.watch(
                "SELECT family_id, user_id, role, status, joined_at, display_name, relationship FROM family_member",
            ) { row ->
                MemberRow(
                    familyId = row.getString(0).orEmpty(),
                    userId = row.getString(1).orEmpty(),
                    role = row.getString(2).orEmpty(),
                    status = row.getString(3).orEmpty(),
                    joinedAt = row.getString(4).orEmpty(),
                    displayName = row.getString(5).orEmpty(),
                    relationship = row.getString(6),
                )
            }
        val children =
            database.watch("SELECT id, family_id, name, birth_date, sex, festive_off, easter FROM child") { row ->
                ChildRow(
                    id = row.getString(0).orEmpty(),
                    familyId = row.getString(1).orEmpty(),
                    name = row.getString(2).orEmpty(),
                    birthDate = row.getString(3).orEmpty(),
                    sex = row.getString(4),
                    festiveOff = row.getString(5),
                    easter = row.getString(6),
                )
            }
        return combine(members, children) { m, c -> familyView(userId, m, c) }.distinctUntilChanged()
    }

    /** Starts syncing again after [disconnect], keeping the phone's copy. */
    suspend fun connect() = engine.connect()

    /** Stops syncing but keeps the phone's copy and the upload queue, as when the phone goes offline. */
    suspend fun disconnect() = database.disconnect()

    /** Keeps syncing in step with sign-in and sign-out for as long as [scope] lives. */
    fun start(scope: CoroutineScope): Job = scope.launch { SyncLifecycle(engine).follow(authState) }

    suspend fun signIn(
        email: String,
        password: String,
    ) {
        client.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
    }

    override suspend fun pendingCount(): Int {
        val sql = "SELECT count(*) FROM ps_crud"
        return database.get(sql) { cursor -> cursor.getLong(0)?.toInt() ?: 0 }
    }

    override suspend fun endSession() {
        onLeaving()
        client.auth.leave()
    }
}
