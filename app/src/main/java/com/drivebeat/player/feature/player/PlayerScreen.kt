package com.drivebeat.player.feature.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drivebeat.player.R
import com.drivebeat.player.core.format.formatDuration
import com.drivebeat.player.domain.model.RepeatMode
import com.drivebeat.player.domain.model.SourceType
import com.drivebeat.player.ui.components.Artwork
import com.drivebeat.player.ui.components.DbIconButton
import com.drivebeat.player.ui.components.PlayPauseButton
import com.drivebeat.player.ui.icons.DbIcons
import com.drivebeat.player.ui.theme.DbColors
import com.drivebeat.player.ui.theme.Dimens

/** Everything the player UI needs; capabilities come from the active source (external sessions vary). */
data class NowPlayingUi(
    val title: String,
    val artist: String,
    val sourceType: SourceType,
    val sourceApp: String?,
    val isPlaying: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val canPrevious: Boolean,
    val canNext: Boolean,
    val canSeek: Boolean,
    val canShuffleRepeat: Boolean,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.OFF,
    val isFavorite: Boolean,
    val artworkSeed: Int,
)

class PlayerActions(
    val onPlayPause: () -> Unit,
    val onPrevious: () -> Unit,
    val onNext: () -> Unit,
    val onSeek: (Long) -> Unit,
    val onShuffle: () -> Unit,
    val onRepeat: () -> Unit,
    val onFavorite: () -> Unit,
    val onSaveTrack: () -> Unit,
    val onOpenQueue: () -> Unit,
    val onOpenApp: () -> Unit,
)

/** Full player: artwork left (~40%), metadata + progress + controls right (~60%). */
@Composable
fun PlayerScreen(state: NowPlayingUi, actions: PlayerActions, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxSize().padding(Dimens.Gutter),
        horizontalArrangement = Arrangement.spacedBy(Dimens.GapLarge),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BoxWithConstraints(Modifier.weight(0.4f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight)
            Artwork(
                seed = state.artworkSeed,
                modifier = Modifier.size(side),
                corner = Dimens.CornerLarge,
                icon = if (state.sourceType == SourceType.EXTERNAL) DbIcons.Smartphone else DbIcons.MusicNote,
            )
        }
        Column(
            modifier = Modifier.weight(0.6f).fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                SourceLabel(state)
                Spacer(Modifier.height(Dimens.GapSmall))
                Text(
                    state.title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    state.artist,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Progress(state, actions.onSeek)
            MainControls(state, actions)
            SecondaryControls(state, actions)
        }
    }
}

@Composable
private fun SourceLabel(state: NowPlayingUi) {
    val (icon, text) = when (state.sourceType) {
        SourceType.LOCAL -> DbIcons.Library to stringResource(R.string.source_local)
        SourceType.ONLINE -> DbIcons.Cloud to stringResource(R.string.source_online)
        SourceType.EXTERNAL -> DbIcons.Smartphone to stringResource(R.string.source_external, state.sourceApp.orEmpty())
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1)
    }
}

@Composable
private fun Progress(state: NowPlayingUi, onSeek: (Long) -> Unit) {
    // Local drag value so dragging does not fight the 1 s progress ticks.
    var dragging by remember { mutableStateOf<Float?>(null) }
    val duration = state.durationMs.coerceAtLeast(1L).toFloat()
    val value = dragging ?: (state.positionMs / duration)
    Column {
        Slider(
            value = value,
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                dragging?.let { onSeek((it * duration).toLong()) }
                dragging = null
            },
            enabled = state.canSeek,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
            modifier = Modifier.fillMaxWidth().height(Dimens.TouchMin),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val shownPos = ((dragging?.times(duration))?.toLong()) ?: state.positionMs
            Text(formatDuration(shownPos), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatDuration(state.durationMs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MainControls(state: NowPlayingUi, actions: PlayerActions) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.canShuffleRepeat) {
            DbIconButton(DbIcons.Shuffle, stringResource(R.string.action_shuffle), actions.onShuffle, active = state.shuffle)
        } else {
            Spacer(Modifier.width(Dimens.Touch))
        }
        DbIconButton(
            DbIcons.SkipPrevious, stringResource(R.string.action_previous), actions.onPrevious,
            enabled = state.canPrevious, size = 64.dp, iconSize = 36.dp,
        )
        PlayPauseButton(state.isPlaying, actions.onPlayPause)
        DbIconButton(
            DbIcons.SkipNext, stringResource(R.string.action_next), actions.onNext,
            enabled = state.canNext, size = 64.dp, iconSize = 36.dp,
        )
        if (state.canShuffleRepeat) {
            DbIconButton(
                icon = if (state.repeat == RepeatMode.ONE) DbIcons.RepeatOne else DbIcons.Repeat,
                contentDescription = stringResource(R.string.action_repeat),
                onClick = actions.onRepeat,
                active = state.repeat != RepeatMode.OFF,
            )
        } else {
            Spacer(Modifier.width(Dimens.Touch))
        }
    }
}

@Composable
private fun SecondaryControls(state: NowPlayingUi, actions: PlayerActions) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.GapSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.sourceType == SourceType.EXTERNAL) {
            DbIconButton(DbIcons.BookmarkAdd, stringResource(R.string.action_save_track), actions.onSaveTrack)
            DbIconButton(DbIcons.OpenInNew, stringResource(R.string.action_open_app), actions.onOpenApp)
            if (!state.canPrevious) {
                Text(
                    stringResource(R.string.player_external_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = DbColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            DbIconButton(
                icon = if (state.isFavorite) DbIcons.Favorite else DbIcons.FavoriteBorder,
                contentDescription = stringResource(R.string.action_favorite),
                onClick = actions.onFavorite,
                active = state.isFavorite,
            )
            DbIconButton(DbIcons.QueueMusic, stringResource(R.string.action_queue), actions.onOpenQueue)
        }
    }
}

/** Compact now-playing bar shown on non-player tabs. Tap the text area to open the full player. */
@Composable
fun MiniPlayerBar(state: NowPlayingUi, onOpen: () -> Unit, onPlayPause: () -> Unit, onNext: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, contentColor = MaterialTheme.colorScheme.onSurface) {
        Row(
            modifier = Modifier.fillMaxWidth().height(Dimens.MiniPlayer).padding(horizontal = Dimens.GapSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f).fillMaxHeight().clickable(onClick = onOpen).padding(horizontal = Dimens.GapSmall),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.Gap),
            ) {
                Artwork(
                    state.artworkSeed, Modifier.size(Dimens.ListArt), corner = Dimens.CornerSmall,
                    icon = if (state.sourceType == SourceType.EXTERNAL) DbIcons.Smartphone else DbIcons.MusicNote,
                )
                Column(Modifier.weight(1f)) {
                    Text(state.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        state.artist, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            PlayPauseButton(state.isPlaying, onPlayPause, size = 48.dp)
            DbIconButton(DbIcons.SkipNext, stringResource(R.string.action_next), onNext, enabled = state.canNext)
        }
    }
}
