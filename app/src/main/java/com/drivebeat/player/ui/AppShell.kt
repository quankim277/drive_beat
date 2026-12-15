package com.drivebeat.player.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.drivebeat.player.R
import com.drivebeat.player.data.mock.MockData
import com.drivebeat.player.feature.downloads.DownloadsScreen
import com.drivebeat.player.feature.library.LibraryScreen
import com.drivebeat.player.feature.player.MiniPlayerBar
import com.drivebeat.player.feature.player.PlayerActions
import com.drivebeat.player.feature.player.PlayerScreen
import com.drivebeat.player.feature.saved.SavedScreen
import com.drivebeat.player.feature.settings.SettingsScreen
import com.drivebeat.player.ui.components.ConnectivityBadge
import com.drivebeat.player.ui.icons.DbIcons
import kotlinx.coroutines.delay

enum class Destination(val icon: ImageVector, @StringRes val label: Int) {
    PLAYER(DbIcons.Play, R.string.nav_player),
    LIBRARY(DbIcons.Library, R.string.nav_library),
    SAVED(DbIcons.Bookmark, R.string.nav_saved),
    DOWNLOADS(DbIcons.Download, R.string.nav_downloads),
    SETTINGS(DbIcons.Settings, R.string.nav_settings),
}

/** Landscape shell: navigation rail (left) + content; mini player on non-player tabs. */
@Composable
fun AppShell(state: AppState, language: String, onLanguage: (String) -> Unit) {
    var destination by rememberSaveable { mutableStateOf(Destination.PLAYER) }

    // Mock playback clock (Phase 1 only).
    LaunchedEffect(state.isPlaying) {
        while (state.isPlaying) {
            delay(1000)
            state.tick()
        }
    }

    val actions = PlayerActions(
        onPlayPause = state::togglePlay,
        onPrevious = { state.skip(-1) },
        onNext = { state.skip(+1) },
        onSeek = state::seekTo,
        onShuffle = { state.shuffle = !state.shuffle },
        onRepeat = state::cycleRepeat,
        onFavorite = state::toggleFavorite,
        onSaveTrack = { destination = Destination.SAVED },
        onOpenQueue = { destination = Destination.LIBRARY },
        onOpenApp = {},
    )

    // Surface provides LocalContentColor = onBackground for every Text below.
    Surface(color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
    Row(Modifier.fillMaxSize().safeDrawingPadding()) {
        NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            header = { ConnectivityBadge(state.connectivity, compact = true, modifier = Modifier.padding(top = 4.dp)) },
        ) {
            Spacer(Modifier.weight(1f))
            Destination.entries.forEach { d ->
                NavigationRailItem(
                    selected = destination == d,
                    onClick = { destination = d },
                    icon = { Icon(d.icon, contentDescription = null) },
                    label = { Text(stringResource(d.label), style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
            Spacer(Modifier.weight(1f))
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Box(Modifier.weight(1f)) {
                when (destination) {
                    Destination.PLAYER -> PlayerScreen(state.nowPlaying, actions)
                    Destination.LIBRARY -> LibraryScreen(
                        tracks = MockData.tracks,
                        playlists = MockData.playlists,
                        favorites = state.favorites.toSet(),
                        currentTrackId = if (state.simulateExternal) null else state.current.id,
                        onPlay = state::play,
                        onImport = {},
                    )
                    Destination.SAVED -> SavedScreen(MockData.saved)
                    Destination.DOWNLOADS -> DownloadsScreen(MockData.downloads)
                    Destination.SETTINGS -> SettingsScreen(state, language, onLanguage)
                }
            }
            if (destination != Destination.PLAYER) {
                MiniPlayerBar(
                    state = state.nowPlaying,
                    onOpen = { destination = Destination.PLAYER },
                    onPlayPause = state::togglePlay,
                    onNext = { state.skip(+1) },
                )
            }
        }
    }
    }
}
