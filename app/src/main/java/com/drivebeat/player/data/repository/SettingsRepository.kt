package com.drivebeat.player.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.drivebeat.player.domain.model.BubbleSize
import com.drivebeat.player.domain.model.PlaybackMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Settings(
    val mode: PlaybackMode = PlaybackMode.SMART,
    val autoplayOnBoot: Boolean = false,
    val overlayEnabled: Boolean = true,
    val overlayCollapseSec: Int = 7,
    val bubbleSize: BubbleSize = BubbleSize.LARGE,
)

private val Context.settingsStore by preferencesDataStore("settings")

class SettingsRepository(context: Context) {
    private val store = context.settingsStore

    val settings: Flow<Settings> = store.data.map { p ->
        val defaults = Settings()
        Settings(
            mode = PlaybackMode.entries.find { it.name == p[MODE] } ?: defaults.mode,
            autoplayOnBoot = p[AUTOPLAY] ?: defaults.autoplayOnBoot,
            overlayEnabled = p[OVERLAY] ?: defaults.overlayEnabled,
            overlayCollapseSec = p[COLLAPSE] ?: defaults.overlayCollapseSec,
            bubbleSize = BubbleSize.entries.find { it.name == p[BUBBLE_SIZE] } ?: defaults.bubbleSize,
        )
    }

    /** Last bubble position in px, null until it was moved. */
    val overlayPosition: Flow<Pair<Int, Int>?> = store.data.map { p ->
        val x = p[OVERLAY_X]
        val y = p[OVERLAY_Y]
        if (x == null || y == null) null else x to y
    }

    suspend fun setOverlayPosition(x: Int, y: Int) {
        store.edit {
            it[OVERLAY_X] = x
            it[OVERLAY_Y] = y
        }
    }

    /** True the first time it is asked about this [boot], false from then on. */
    suspend fun claimBoot(boot: Int): Boolean {
        var first = false
        store.edit {
            first = it[LAST_BOOT] != boot
            it[LAST_BOOT] = boot
        }
        return first
    }

    suspend fun setMode(mode: PlaybackMode) { store.edit { it[MODE] = mode.name } }
    suspend fun setAutoplayOnBoot(on: Boolean) { store.edit { it[AUTOPLAY] = on } }
    suspend fun setOverlayEnabled(on: Boolean) { store.edit { it[OVERLAY] = on } }
    suspend fun setOverlayCollapseSec(sec: Int) { store.edit { it[COLLAPSE] = sec } }
    suspend fun setBubbleSize(size: BubbleSize) { store.edit { it[BUBBLE_SIZE] = size.name } }

    private companion object {
        val MODE = stringPreferencesKey("mode")
        val AUTOPLAY = booleanPreferencesKey("autoplay_on_boot")
        val OVERLAY = booleanPreferencesKey("overlay_enabled")
        val BUBBLE_SIZE = stringPreferencesKey("bubble_size")
        val LAST_BOOT = intPreferencesKey("last_boot")
        val OVERLAY_X = intPreferencesKey("overlay_x")
        val OVERLAY_Y = intPreferencesKey("overlay_y")
        val COLLAPSE = intPreferencesKey("overlay_collapse_sec")
    }
}
