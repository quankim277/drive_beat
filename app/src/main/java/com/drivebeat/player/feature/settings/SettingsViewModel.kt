package com.drivebeat.player.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drivebeat.player.data.repository.Settings
import com.drivebeat.player.data.repository.SettingsRepository
import com.drivebeat.player.domain.model.BubbleSize
import com.drivebeat.player.domain.model.PlaybackMode
import com.drivebeat.player.playback.external.ExternalSessionController
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val repository: SettingsRepository, externalSessions: ExternalSessionController) : ViewModel() {
    /** Notification Access, needed to see what other apps play. */
    val hasExternalAccess: StateFlow<Boolean> = externalSessions.hasAccess

    val settings: StateFlow<Settings> =
        repository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Settings())

    fun setMode(mode: PlaybackMode) { viewModelScope.launch { repository.setMode(mode) } }
    fun setAutoplayOnBoot(on: Boolean) { viewModelScope.launch { repository.setAutoplayOnBoot(on) } }
    fun setOverlayEnabled(on: Boolean) { viewModelScope.launch { repository.setOverlayEnabled(on) } }
    fun setOverlayCollapseSec(sec: Int) { viewModelScope.launch { repository.setOverlayCollapseSec(sec) } }
    fun setBubbleSize(size: BubbleSize) { viewModelScope.launch { repository.setBubbleSize(size) } }
}
