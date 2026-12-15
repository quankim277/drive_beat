package com.drivebeat.player.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drivebeat.player.R
import com.drivebeat.player.core.format.formatDuration
import com.drivebeat.player.domain.model.Connectivity
import com.drivebeat.player.domain.model.PlayerSource
import com.drivebeat.player.domain.model.RepeatMode
import com.drivebeat.player.domain.model.SourceType
import com.drivebeat.player.ui.components.Artwork
import com.drivebeat.player.ui.components.ConnectivityBadge
import com.drivebeat.player.ui.components.DbChip
import com.drivebeat.player.ui.components.DbIconButton
import com.drivebeat.player.ui.components.DbPillButton
import com.drivebeat.player.ui.components.DbSlider
import com.drivebeat.player.ui.components.PlayPauseButton
import com.drivebeat.player.ui.components.StatusPill
import com.drivebeat.player.ui.icons.DbIcons
import com.drivebeat.player.ui.theme.Dimens
import com.drivebeat.player.ui.theme.TimeTextStyle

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
    /** A playable file exists on the device (always false for external sessions). */
    val isOfflineReady: Boolean = false,
)

/** One entry of the source switcher; [available] is false when the app has no media session. */
data class SourceOption(val source: PlayerSource, val selected: Boolean, val available: Boolean)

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
    val onDownload: () -> Unit,
    val onSource: (PlayerSource) -> Unit,
)

/** Full player: source switcher + network on top, artwork left (~40%), metadata + controls right (~60%). */
@Composable
fun PlayerScreen(
    state: NowPlayingUi,
    sources: List<SourceOption>,
    connectivity: Connectivity,
    actions: PlayerActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = Dimens.GapSmall)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(Dimens.TouchMin),
            horizontalArrangement = Arrangement.spacedBy(Dimens.GapSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            sources.forEach { SourceChip(it, actions.onSource) }
            Spacer(Modifier.weight(1f))
            ConnectivityBadge(connectivity)
        }
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = Dimens.GapSmall),
            horizontalArrangement = Arrangement.spacedBy(Dimens.GapLarge),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BoxWithConstraints(Modifier.weight(0.4f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                ArtworkWithSource(state, Modifier.size(minOf(maxWidth, maxHeight)))
            }
            Column(
                modifier = Modifier.weight(0.6f).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    AvailabilityPill(state, connectivity)
                    Spacer(Modifier.height(4.dp))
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
                SecondaryControls(state, connectivity, actions)
                Progress(state, actions.onSeek)
                MainControls(state, actions)
            }
        }
    }
}

@Composable
private fun SourceChip(option: SourceOption, onSource: (PlayerSource) -> Unit) {
    val (icon, text) = when (option.source) {
        PlayerSource.LOCAL -> DbIcons.Folder to R.string.source_chip_local
        PlayerSource.YOUTUBE -> DbIcons.Video to R.string.source_youtube
        PlayerSource.ZING -> DbIcons.Album to R.string.source_zing
    }
    val label = stringResource(text)
    val unavailable = stringResource(R.string.source_unavailable, label)
    DbChip(
        label = label,
        selected = option.selected,
        modifier = if (option.available) Modifier else Modifier.semantics { contentDescription = unavailable },
        icon = icon,
        enabled = option.available,
        cyan = option.source != PlayerSource.LOCAL,
        onClick = { onSource(option.source) },
    )
}

@Composable
private fun ArtworkWithSource(state: NowPlayingUi, modifier: Modifier) {
    val (icon, text) = when (state.sourceType) {
        SourceType.LOCAL -> DbIcons.Folder to stringResource(R.string.source_local)
        SourceType.ONLINE -> DbIcons.Cloud to stringResource(R.string.source_online)
        SourceType.EXTERNAL -> DbIcons.Smartphone to stringResource(R.string.source_external, state.sourceApp.orEmpty())
    }
    val colors = MaterialTheme.colorScheme
    val tint = if (state.sourceType == SourceType.LOCAL) colors.primary else colors.secondary
    val shape = RoundedCornerShape(Dimens.CornerLarge)
    val labelShape = RoundedCornerShape(Dimens.CornerSmall)
    Box(modifier) {
        Artwork(
            seed = state.artworkSeed,
            modifier = Modifier.fillMaxSize().border(1.dp, colors.outlineVariant, shape),
            corner = Dimens.CornerLarge,
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(Dimens.GapSmall)
                .background(colors.background, labelShape)
                .border(1.dp, colors.outlineVariant, labelShape)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Says whether the track survives losing the network. External sessions are control-only, never downloadable. */
@Composable
private fun AvailabilityPill(state: NowPlayingUi, connectivity: Connectivity) {
    val colors = MaterialTheme.colorScheme
    when {
        state.sourceType == SourceType.EXTERNAL ->
            StatusPill(DbIcons.Smartphone, stringResource(R.string.track_control_only), colors.onSurfaceVariant)
        state.isOfflineReady ->
            StatusPill(DbIcons.CheckCircle, stringResource(R.string.badge_offline_ready), colors.onPrimaryContainer)
        connectivity == Connectivity.ONLINE ->
            StatusPill(DbIcons.Download, stringResource(R.string.track_download_available), colors.secondary)
        else -> StatusPill(DbIcons.CloudOff, stringResource(R.string.track_needs_network), colors.onSurfaceVariant)
    }
}

@Composable
private fun Progress(state: NowPlayingUi, onSeek: (Long) -> Unit) {
    // Local drag value so dragging does not fight the 1 s progress ticks.
    var dragging by remember { mutableStateOf<Float?>(null) }
    val duration = state.durationMs.coerceAtLeast(1L).toFloat()
    val value = dragging ?: (state.positionMs / duration)
    Column {
        DbSlider(
            value = value,
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                dragging?.let { onSeek((it * duration).toLong()) }
                dragging = null
            },
            enabled = state.canSeek,
            modifier = Modifier.fillMaxWidth(),
        )
        // Pulled up into the empty part of the slider's 48dp touch area.
        Row(Modifier.fillMaxWidth().offset(y = (-10).dp), horizontalArrangement = Arrangement.SpaceBetween) {
            val shownPos = ((dragging?.times(duration))?.toLong()) ?: state.positionMs
            Text(formatDuration(shownPos), style = TimeTextStyle)
            Text(formatDuration(state.durationMs), style = TimeTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            enabled = state.canPrevious, filled = true, iconSize = 32.dp,
        )
        PlayPauseButton(state.isPlaying, actions.onPlayPause)
        DbIconButton(
            DbIcons.SkipNext, stringResource(R.string.action_next), actions.onNext,
            enabled = state.canNext, filled = true, iconSize = 32.dp,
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
private fun SecondaryControls(state: NowPlayingUi, connectivity: Connectivity, actions: PlayerActions) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.Gap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.sourceType == SourceType.EXTERNAL) {
            // Saving only stores a local bookmark, so it also works offline.
            DbPillButton(DbIcons.BookmarkAdd, stringResource(R.string.action_save_track), actions.onSaveTrack)
            DbPillButton(DbIcons.OpenInNew, stringResource(R.string.action_open_app), actions.onOpenApp)
        } else {
            DbIconButton(
                icon = if (state.isFavorite) DbIcons.Favorite else DbIcons.FavoriteBorder,
                contentDescription = stringResource(R.string.action_favorite),
                onClick = actions.onFavorite,
                active = state.isFavorite,
                filled = true,
                size = Dimens.TouchMin,
                iconSize = 24.dp,
            )
            DbPillButton(DbIcons.QueueMusic, stringResource(R.string.action_queue), actions.onOpenQueue)
            if (!state.isOfflineReady) {
                DbIconButton(
                    icon = DbIcons.Download,
                    contentDescription = stringResource(R.string.action_download),
                    onClick = actions.onDownload,
                    enabled = connectivity == Connectivity.ONLINE,
                    filled = true,
                    size = Dimens.TouchMin,
                    iconSize = 24.dp,
                )
            }
        }
    }
}

/** Compact now-playing bar shown on non-player tabs. Tap the text area to open the full player. */
@Composable
fun MiniPlayerBar(
    state: NowPlayingUi,
    connectivity: Connectivity,
    onOpen: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
            ConnectivityBadge(connectivity, Modifier.padding(horizontal = Dimens.Gap), compact = true)
            PlayPauseButton(state.isPlaying, onPlayPause, size = 48.dp)
            DbIconButton(DbIcons.SkipNext, stringResource(R.string.action_next), onNext, enabled = state.canNext)
        }
    }
}
