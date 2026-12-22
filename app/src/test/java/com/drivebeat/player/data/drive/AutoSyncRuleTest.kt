package com.drivebeat.player.data.drive

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoSyncRuleTest {
    private val now = 10 * AUTO_SYNC_INTERVAL_MS
    private fun lastAt(ms: Long) = SyncStatus(last = SyncResult(ms, 0, 0, 0, 0, null))

    @Test fun `never synced runs at once`() {
        assertTrue(shouldAutoSync(DriveAutoMode.ALWAYS, metered = true, SyncStatus(), now))
    }

    @Test fun `off never runs`() {
        assertFalse(shouldAutoSync(DriveAutoMode.OFF, metered = false, SyncStatus(), now))
    }

    @Test fun `unmetered mode skips metered networks`() {
        assertFalse(shouldAutoSync(DriveAutoMode.UNMETERED, metered = true, SyncStatus(), now))
        assertTrue(shouldAutoSync(DriveAutoMode.UNMETERED, metered = false, SyncStatus(), now))
    }

    @Test fun `waits for the interval after the last run`() {
        assertFalse(shouldAutoSync(DriveAutoMode.ALWAYS, false, lastAt(now - AUTO_SYNC_INTERVAL_MS + 1), now))
        assertTrue(shouldAutoSync(DriveAutoMode.ALWAYS, false, lastAt(now - AUTO_SYNC_INTERVAL_MS), now))
    }

    @Test fun `a clock that went backwards counts as due`() {
        assertTrue(shouldAutoSync(DriveAutoMode.ALWAYS, false, lastAt(now + 1_000), now))
    }

    @Test fun `a run cut off by the network goes on as soon as it is back`() {
        val cut = SyncStatus(last = SyncResult(now - 1_000, 34, 0, 0, 0, DriveError.NETWORK, pendingBytes = 1))
        assertTrue(shouldAutoSync(DriveAutoMode.ALWAYS, false, cut, now))
        assertFalse(shouldAutoSync(DriveAutoMode.UNMETERED, metered = true, cut, now))
    }

    @Test fun `a run cut off by a power cut goes on as soon as the network is up`() {
        val cut = SyncStatus(last = interruptedResult(sinceMs = now - 1_000, pendingBytes = 0))
        assertTrue(shouldAutoSync(DriveAutoMode.ALWAYS, false, cut, now))
        assertFalse(shouldAutoSync(DriveAutoMode.OFF, false, cut, now))
    }

    @Test fun `other errors wait for the interval`() {
        for (error in listOf(DriveError.AUTH, DriveError.FOLDER_GONE, DriveError.NEEDS_CONFIRM, DriveError.NO_SPACE)) {
            val failed = SyncStatus(last = SyncResult(now - 1_000, 0, 0, 0, 0, error))
            assertFalse(error.name, shouldAutoSync(DriveAutoMode.ALWAYS, false, failed, now))
        }
    }

    @Test fun `never starts a second run`() {
        assertFalse(shouldAutoSync(DriveAutoMode.ALWAYS, false, SyncStatus(running = true), now))
    }
}
