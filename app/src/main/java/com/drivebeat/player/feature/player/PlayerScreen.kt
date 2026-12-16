package com.drivebeat.player.feature.player

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drivebeat.player.R
import com.drivebeat.player.core.format.formatDuration
import com.drivebeat.player.domain.model.Connectivity
import com.drivebeat.player.domain.model.RepeatMode
import com.drivebeat.player.domain.model.SourceType
import com.drivebeat.player.playback.external.ResumeOffer
import com.drivebeat.player.ui.components.Artwork
import com.drivebeat.player.ui.components.ConnectivityBadge
import com.drivebeat.player.ui.components.DbIconButton
import com.drivebeat.player.ui.components.DbPillButton
import com.drivebeat.player.ui.components.DbSlider
import com.drivebeat.player.ui.components.EmptyState
import com.drivebeat.player.ui.components.PlayPauseButton
import com.drivebeat.player.ui.components.ResumeOfferButton
import com.drivebeat.player.ui.components.StatusPill
import com.drivebeat.player.ui.icons.DbIcons
import com.drivebeat.player.ui.icons.sourceIcon
import com.drivebeat.player.ui.theme.Dimens
import com.drivebeat.player.ui.theme.TimeTextStyle

/** Everything the player UI needs; capabilities come from the active source (external sessions vary). */
data class NowPlayingUi(
    val title: String,
    val artist: String?,
    val sourceType: SourceType,
    val sourceApp: String?,
    val isPlaying: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val canPlayPause: Boolean = true,
    val canPrevious: Boolean,
    val canNext: Boolean,
    val canSeek: Boolean,
    val canShuffleRepeat: Boolean,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.OFF,
    val isFavorite: Boolean,
    /** Bookmarked from another app. */
    val isSaved: Boolean = false,
    /** Another app lost its Internet: offer to continue with the music on the device. */
    val suggestLocal: Boolean = false,
    val artworkSeed: Int,
    /** Local file holding the embedded cover, if any. */
    val artworkUri: String? = null,
    /** Cover handed over by another app. */
    val artwork: Bitmap? = null,
    /** A playable file exists on the device (always false for external sessions). */
    val isOfflineReady: Boolean = false,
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
    val onPlayLocal: () -> Unit,
    val onResume: () -> Unit,
    val onDownload: () -> Unit,
)

/** Full player: artwork + source label left (~40%), metadata + controls right (~60%). */
@Composable
fun PlayerScreen(
    state: NowPlayingUi,
    connectivity: Connectivity,
    offer: ResumeOffer?,
    actions: PlayerActions,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = Dimens.Gutter),
        horizontalArrangement = Arrangement.spacedBy(Dimens.GapLarge),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BoxWithConstraints(Modifier.weight(0.4f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            ArtworkWithSource(state, Modifier.size(minOf(maxWidth, maxHeight)))
            if (offer != null) ResumeOfferButton(offer, actions.onResume, Modifier.align(Alignment.BottomCenter))
        }
        Column(
            modifier = Modifier.weight(0.6f).fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvailabilityPill(state, connectivity)
                    ConnectivityBadge(connectivity)
                }
                Spacer(Modifier.height(Dimens.Gap))
                Text(
                    state.title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    state.artist ?: stringResource(R.string.unknown_artist),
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

/** Shown before anything is queued: one big Play that starts the library. With [externalOnly] other apps have to start first. */
@Composable
fun NothingPlaying(
    connectivity: Connectivity,
    externalOnly: Boolean,
    offer: ResumeOffer?,
    actions: PlayerActions,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = Dimens.Gutter)) {
        ConnectivityBadge(connectivity, Modifier.align(Alignment.TopEnd))
        EmptyState(stringResource(R.string.player_nothing)) {
            if (!externalOnly) PlayPauseButton(isPlaying = false, onClick = actions.onPlayPause)
            Text(
                stringResource(if (externalOnly) R.string.player_external_hint else R.string.player_nothing_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (offer != null) ResumeOfferButton(offer, actions.onResume, Modifier.widthIn(max = 420.dp))
        }
    }
}

/** The icon only reports where the current track comes from; DriveBeat does not switch sources. */
@Composable
private fun ArtworkWithSource(state: NowPlayingUi, modifier: Modifier) {
    val name = when (state.sourceType) {
        SourceType.LOCAL -> stringResource(R.string.source_local)
        SourceType.ONLINE -> stringResource(R.string.source_online)
        SourceType.EXTERNAL -> state.sourceApp.orEmpty()
    }
    val colors = MaterialTheme.colorScheme
    val isLocal = state.sourceType == SourceType.LOCAL
    val tint = if (isLocal) colors.primary else colors.secondary
    val shape = RoundedCornerShape(Dimens.CornerLarge)
    val labelShape = RoundedCornerShape(Dimens.CornerSmall)
    Box(modifier) {
        Artwork(
            seed = state.artworkSeed,
            modifier = Modifier.fillMaxSize().border(1.dp, colors.outlineVariant, shape),
            corner = Dimens.CornerLarge,
            uri = state.artworkUri,
            bitmap = state.artwork,
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(Dimens.GapSmall)
                .size(36.dp)
                .background(if (isLocal) colors.primaryContainer else colors.secondaryContainer, labelShape)
                .border(1.dp, tint, labelShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(sourceIcon(state.sourceType, state.sourceApp), contentDescription = name, tint = tint, modifier = Modifier.size(22.dp))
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
            StatusPill(DbIcons.OfflinePin, stringResource(R.string.badge_offline_ready), colors.onPrimaryContainer)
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
        PlayPauseButton(state.isPlaying, actions.onPlayPause, enabled = state.canPlayPause)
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
            DbPillButton(
                if (state.isSaved) DbIcons.Bookmark else DbIcons.BookmarkAdd,
                stringResource(if (state.isSaved) R.string.action_track_saved else R.string.action_save_track),
                actions.onSaveTrack,
            )
            // Takes the place of "open app", which is of little use without a network.
            if (state.suggestLocal) {
                DbPillButton(DbIcons.SourceLocal, stringResource(R.string.action_play_offline), actions.onPlayLocal, highlighted = true)
            } else {
                DbPillButton(DbIcons.OpenInNew, stringResource(R.string.action_open_app), actions.onOpenApp)
            }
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
                    icon = if (state.sourceType == SourceType.EXTERNAL) sourceIcon(state.sourceType, state.sourceApp) else DbIcons.MusicNote,
                    uri = state.artworkUri,
                    bitmap = state.artwork,
                )
                Column(Modifier.weight(1f)) {
                    Text(state.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        state.artist ?: stringResource(R.string.unknown_artist), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            ConnectivityBadge(connectivity, Modifier.padding(horizontal = Dimens.Gap), compact = true)
            PlayPauseButton(state.isPlaying, onPlayPause, size = 48.dp, enabled = state.canPlayPause)
            DbIconButton(DbIcons.SkipNext, stringResource(R.string.action_next), onNext, enabled = state.canNext)
        }
    }
}
