package com.alezenonos.nestbaby.sync

/** What the Today header says about this phone's sync, in the words the owner chose. */
enum class SyncLabel(
    val text: String,
) {
    SYNCED("Synced"),
    SYNCING("Syncing…"),
    OFFLINE("Offline, will sync later"),
}

/**
 * The header's label. Without a connection to the sync service the phone is offline, and its changes wait
 * on the phone. Connected, it is syncing while it sends or fetches ([busy]), while [waitingChanges] of its
 * own are still to be sent, and until its first sync has finished ([hasSynced]); otherwise it is synced.
 */
fun syncLabel(
    connected: Boolean,
    busy: Boolean,
    hasSynced: Boolean,
    waitingChanges: Int,
): SyncLabel =
    when {
        !connected -> SyncLabel.OFFLINE
        busy || !hasSynced || waitingChanges > 0 -> SyncLabel.SYNCING
        else -> SyncLabel.SYNCED
    }
