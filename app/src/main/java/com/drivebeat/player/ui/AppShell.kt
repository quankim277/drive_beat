package com.drivebeat.player.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.drivebeat.player.R
import com.drivebeat.player.data.mock.MockData
import com.drivebeat.player.domain.model.PlayerSource
import com.drivebeat.player.feature.downloads.DownloadsScreen
import com.drivebeat.player.feature.library.LibraryScreen
import com.drivebeat.player.feature.player.MiniPlayerBar
import com.drivebeat.player.feature.player.PlayerActions
import com.drivebeat.player.feature.player.PlayerScreen
import com.drivebeat.player.feature.saved.SavedScreen
import com.drivebeat.player.feature.settings.SettingsScreen
import com.drivebeat.player.ui.icons.DbIcons
import com.drivebeat.player.ui.theme.Dimens
import kotlinx.coroutines.delay

enum class Destination(val icon: ImageVector, @StringRes val label: Int) {
    PLAYER(DbIcons.PlayCircle, R.string.nav_player),
    LIBRARY(DbIcons.Library, R.string.nav_library),
    SAVED(DbIcons.Bookmark, R.string.nav_saved),
    DOWNLOADS(DbIcons.Download, R.string.nav_downloads),
    SETTINGS(DbIcons.Settings, R.string.nav_settings),
}

/** Landscape shell: 64dp icon rail (left) + content; mini player on non-player tabs. */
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
        onDownload = { destination = Destination.DOWNLOADS },
        onSource = state::selectSource,
    )

    // Surface provides LocalContentColor = onBackground for every Text below.
    Surface(color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
    Row(Modifier.fillMaxSize().safeDrawingPadding()) {
        IconRail(destination) { destination = it }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Box(Modifier.weight(1f)) {
                when (destination) {
                    Destination.PLAYER -> PlayerScreen(
                        state = state.nowPlaying,
                        sources = state.sourceOptions,
                        connectivity = state.connectivity,
                        actions = actions,
                    )
                    Destination.LIBRARY -> LibraryScreen(
                        tracks = MockData.tracks,
                        playlists = MockData.playlists,
                        favorites = state.favorites.toSet(),
                        currentTrackId = if (state.source != PlayerSource.LOCAL) null else state.current.id,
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
                    connectivity = state.connectivity,
                    onOpen = { destination = Destination.PLAYER },
                    onPlayPause = state::togglePlay,
                    onNext = { state.skip(+1) },
                )
            }
        }
    }
    }
}

/** Icon-only rail (labels exposed to accessibility); Settings is pinned to the bottom. */
@Composable
private fun IconRail(selected: Destination, onSelect: (Destination) -> Unit) {
    Row(Modifier.width(Dimens.Rail).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight().selectableGroup().padding(vertical = Dimens.Gap),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.GapSmall),
        ) {
            val shape = RoundedCornerShape(Dimens.Corner)
            Box(
                Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, shape)
                    .border(1.dp, MaterialTheme.colorScheme.primary, shape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(DbIcons.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Destination.entries.forEach { d ->
                if (d == Destination.SETTINGS) Spacer(Modifier.weight(1f))
                RailItem(d, d == selected) { onSelect(d) }
            }
        }
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun RailItem(d: Destination, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(Dimens.Corner)
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(Dimens.TouchMin)
            .clip(shape)
            .then(
                if (selected) Modifier.background(colors.surfaceContainerHigh).border(1.dp, colors.outlineVariant, shape)
                else Modifier,
            )
            .selectable(selected = selected, onClick = onClick, role = Role.Tab),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            d.icon,
            contentDescription = stringResource(d.label),
            tint = if (selected) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.size(26.dp),
        )
    }
}
