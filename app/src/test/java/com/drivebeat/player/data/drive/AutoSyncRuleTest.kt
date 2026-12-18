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

    @Test fun `never starts a second run`() {
        assertFalse(shouldAutoSync(DriveAutoMode.ALWAYS, false, SyncStatus(running = true), now))
    }
}
