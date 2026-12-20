package com.alezenonos.nestbaby.sync

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

// Expected values follow the owner's decision of 2026-12-20 (issue #47): the Today header says "Synced",
// "Syncing…" or "Offline, will sync later".
class SyncLabelTest {
    private fun label(
        connected: Boolean = true,
        busy: Boolean = false,
        hasSynced: Boolean = true,
        waiting: Int = 0,
    ) = syncLabel(connected = connected, busy = busy, hasSynced = hasSynced, waitingChanges = waiting)

    @Test
    fun `connected with nothing to send or fetch is synced`() {
        assertEquals(SyncLabel.SYNCED, label())
        assertEquals("Synced", SyncLabel.SYNCED.text)
    }

    @Test
    fun `connected while sending, fetching, holding changes or before the first sync is syncing`() {
        assertEquals(SyncLabel.SYNCING, label(busy = true))
        assertEquals(SyncLabel.SYNCING, label(waiting = 1))
        assertEquals(SyncLabel.SYNCING, label(hasSynced = false))
        assertEquals("Syncing…", SyncLabel.SYNCING.text)
    }

    @Test
    fun `not connected is offline, whatever else is true`() {
        assertEquals(SyncLabel.OFFLINE, label(connected = false))
        assertEquals(SyncLabel.OFFLINE, label(connected = false, busy = true, waiting = 3, hasSynced = false))
        assertEquals("Offline, will sync later", SyncLabel.OFFLINE.text)
    }
}
