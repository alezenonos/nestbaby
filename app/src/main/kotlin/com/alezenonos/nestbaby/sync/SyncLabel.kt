package com.alezenonos.nestbaby.sync

/** What the Today header says about this phone's sync, in the words the owner chose. */
enum class SyncLabel(
    val text: String,
) {
    SYNCED("Synced"),
    SYNCING("Syncing…"),
    OFFLINE("Offline, will sync later"),
    WAITING("Waiting to sync"),
}

/** What Today says about this phone's sync: the header's [label], and the changes a daily limit has [held], if any. */
data class SyncNews(
    val label: SyncLabel,
    val held: HeldChanges? = null,
)

/**
 * The header's label. Without a connection to the sync service the phone is offline, and its changes wait
 * on the phone. Connected, it is syncing while it sends or fetches ([busy]), while [waitingChanges] of its
 * own are still to be sent, and until its first sync has finished ([hasSynced]); otherwise it is synced.
 * When a daily limit holds its changes back ([limited]) it says they wait.
 */
fun syncLabel(
    connected: Boolean,
    busy: Boolean,
    hasSynced: Boolean,
    waitingChanges: Int,
    limited: Boolean = false,
): SyncLabel =
    when {
        !connected -> SyncLabel.OFFLINE
        limited && waitingChanges > 0 -> SyncLabel.WAITING
        busy || !hasSynced || waitingChanges > 0 -> SyncLabel.SYNCING
        else -> SyncLabel.SYNCED
    }
