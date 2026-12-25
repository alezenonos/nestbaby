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
        limited: Boolean = false,
    ) = syncLabel(connected, busy, hasSynced, waitingChanges = waiting, limited = limited)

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

    // Daily entry limit design, 2026-12-25.
    @Test
    fun `connected with changes the daily limit holds back is waiting, even while asking again`() {
        assertEquals(SyncLabel.WAITING, label(waiting = 3, limited = true))
        assertEquals(SyncLabel.WAITING, label(waiting = 3, limited = true, busy = true))
        assertEquals("Waiting to sync", SyncLabel.WAITING.text)
    }

    @Test
    fun `the limit says nothing offline or with nothing waiting`() {
        assertEquals(SyncLabel.OFFLINE, label(connected = false, waiting = 3, limited = true))
        assertEquals(SyncLabel.SYNCED, label(waiting = 0, limited = true))
    }
}
