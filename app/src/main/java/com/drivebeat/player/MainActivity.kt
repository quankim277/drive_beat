package com.drivebeat.player

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.drivebeat.player.core.locale.AppLocale
import com.drivebeat.player.feature.downloads.DriveViewModel
import com.drivebeat.player.feature.library.LibraryViewModel
import com.drivebeat.player.feature.overlay.OverlayService
import com.drivebeat.player.feature.player.PlayerViewModel
import com.drivebeat.player.feature.saved.SavedViewModel
import com.drivebeat.player.feature.settings.SettingsViewModel
import com.drivebeat.player.ui.AppShell
import com.drivebeat.player.ui.components.LocalArtworkLoader
import com.drivebeat.player.ui.theme.DriveBeatTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val container get() = (application as DriveBeatApp).container

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLocale.ensureDefault(this)
        // Dark-only app: force light system-bar icons regardless of system night mode.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val language = AppLocale.current(this)
        // Runs again on every return to the app, e.g. from the overlay permission screen.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                container.settings.settings.map { it.overlayEnabled }.distinctUntilChanged()
                    .collect { if (it) OverlayService.start(this@MainActivity) }
            }
        }
        setContent {
            DriveBeatTheme {
                CompositionLocalProvider(LocalArtworkLoader provides container.artwork) {
                    AppShell(
                        player = viewModel { PlayerViewModel(container) },
                        library = viewModel { LibraryViewModel(container.library, container.audioPermission) },
                        saved = viewModel { SavedViewModel(container.savedTracks, container.library) },
                        settings = viewModel { SettingsViewModel(container.settings, container.externalSessions) },
                        drive = viewModel { DriveViewModel(container.driveConfig, container.driveSync, container.connectivity.state) },
                        language = language,
                        onLanguage = { tag -> AppLocale.set(this, tag) },
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // The user may be coming back from the Notification Access screen.
        container.externalSessions.refreshAccess()
        container.appVisible.value = true
    }

    override fun onStop() {
        container.appVisible.value = false
        super.onStop()
    }
}
