package com.drivebeat.player.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drivebeat.player.R
import com.drivebeat.player.domain.model.PlaybackMode
import com.drivebeat.player.feature.downloads.DownloadsScreen
import com.drivebeat.player.feature.downloads.DriveViewModel
import com.drivebeat.player.feature.library.LibraryScreen
import com.drivebeat.player.feature.library.LibraryViewModel
import com.drivebeat.player.feature.player.MiniPlayerBar
import com.drivebeat.player.feature.player.NothingPlaying
import com.drivebeat.player.feature.player.PlayerActions
import com.drivebeat.player.feature.player.PlayerScreen
import com.drivebeat.player.feature.player.PlayerViewModel
import com.drivebeat.player.feature.player.QueueScreen
import com.drivebeat.player.feature.saved.SavedScreen
import com.drivebeat.player.feature.saved.SavedViewModel
import com.drivebeat.player.feature.settings.SettingsScreen
import com.drivebeat.player.feature.settings.SettingsViewModel
import com.drivebeat.player.ui.icons.DbIcons
import com.drivebeat.player.ui.theme.Dimens

enum class Destination(val icon: ImageVector, @StringRes val label: Int) {
    PLAYER(DbIcons.PlayCircle, R.string.nav_player),
    LIBRARY(DbIcons.Library, R.string.nav_library),
    SAVED(DbIcons.Bookmark, R.string.nav_saved),
    DOWNLOADS(DbIcons.Download, R.string.nav_downloads),
    SETTINGS(DbIcons.Settings, R.string.nav_settings),
}

/** Landscape shell: 64dp icon rail (left) + content; mini player on non-player tabs. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppShell(
    player: PlayerViewModel,
    library: LibraryViewModel,
    saved: SavedViewModel,
    settings: SettingsViewModel,
    drive: DriveViewModel,
    language: String,
    onLanguage: (String) -> Unit,
) {
    var destination by rememberSaveable { mutableStateOf(Destination.PLAYER) }
    var showQueue by rememberSaveable { mutableStateOf(false) }
    val nowPlaying by player.nowPlaying.collectAsStateWithLifecycle()
    val connectivity by player.connectivity.collectAsStateWithLifecycle()
    val queue by player.queue.collectAsStateWithLifecycle()
    val mode by player.mode.collectAsStateWithLifecycle()
    val offer by player.resumeOffer.collectAsStateWithLifecycle()
    val playPause = { player.playPause(onLibraryEmpty = { destination = Destination.LIBRARY }) }

    val context = LocalContext.current
    val failedMessage by rememberUpdatedState(stringResource(R.string.player_failed))
    LaunchedEffect(player) {
        player.failedTracks.collect { title ->
            Toast.makeText(context, failedMessage.format(title), Toast.LENGTH_LONG).show()
        }
    }
    // New files may have been copied while the app was in the background.
    LifecycleStartEffect(library) {
        library.refresh()
        onStopOrDispose { }
    }
    BackHandler(enabled = destination != Destination.PLAYER) { destination = Destination.PLAYER }
    BackHandler(enabled = destination == Destination.PLAYER && showQueue) { showQueue = false }

    val actions = remember(player) {
        PlayerActions(
            onPlayPause = playPause,
            onPrevious = player::previous,
            onNext = player::next,
            onSeek = player::seekTo,
            onShuffle = player::toggleShuffle,
            onRepeat = player::cycleRepeat,
            onFavorite = player::toggleFavorite,
            onSaveTrack = player::toggleSaved,
            onOpenQueue = { showQueue = true },
            onOpenApp = { player.openSourceApp() },
            onPlayLocal = player::playLocal,
            onResume = player::acceptResume,
            onDownload = { destination = Destination.DOWNLOADS },
        )
    }

    // Surface provides LocalContentColor = onBackground for every Text below.
    Surface(color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
        Row(Modifier.fillMaxSize().safeDrawingPadding()) {
            IconRail(destination) {
                destination = it
                showQueue = false
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                val current = nowPlaying
                Box(Modifier.weight(1f)) {
                    when (destination) {
                        Destination.PLAYER -> when {
                            showQueue -> QueueScreen(queue, player::playQueueItem, player::removeQueueItem, onBack = { showQueue = false })
                            current == null -> NothingPlaying(connectivity, mode == PlaybackMode.EXTERNAL_CONTROL, offer, actions)
                            else -> PlayerScreen(current, connectivity, offer, actions)
                        }
                        Destination.LIBRARY -> LibraryScreen(library, queue.current?.trackId, player::play)
                        Destination.SAVED -> SavedScreen(saved, player::play)
                        Destination.DOWNLOADS -> DownloadsScreen(drive)
                        Destination.SETTINGS -> SettingsScreen(settings, language, onLanguage)
                    }
                }
                // Hidden while typing: the keyboard already takes half of the screen.
                if (current != null && !WindowInsets.isImeVisible && (destination != Destination.PLAYER || showQueue)) {
                    MiniPlayerBar(
                        state = current,
                        connectivity = connectivity,
                        onOpen = {
                            destination = Destination.PLAYER
                            showQueue = false
                        },
                        onPlayPause = playPause,
                        onNext = player::next,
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
                Icon(DbIcons.Brand, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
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
