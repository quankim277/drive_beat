package com.drivebeat.player.feature.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drivebeat.player.R
import com.drivebeat.player.domain.model.BubbleSize
import com.drivebeat.player.domain.model.Connectivity
import com.drivebeat.player.domain.model.SourceType
import com.drivebeat.player.feature.player.NowPlayingUi
import com.drivebeat.player.ui.components.Artwork
import com.drivebeat.player.ui.components.ConnectivityBadge
import com.drivebeat.player.ui.components.DbIconButton
import com.drivebeat.player.ui.components.PlayPauseButton
import com.drivebeat.player.ui.icons.DbIcons
import com.drivebeat.player.ui.icons.sourceIcon
import com.drivebeat.player.ui.theme.Dimens

object MiniPlayerSize {
    fun bubble(size: BubbleSize) = if (size == BubbleSize.SMALL) 56.dp else 72.dp
    /** Wider for other apps: their bar has one more button (Save). */
    fun barWidth(external: Boolean) = if (external) 500.dp else 448.dp
    val BarHeight = 72.dp
    /** Extra row above the bar for the resume offer, including its gap. */
    val OfferHeight = 56.dp
}

/** Collapsed state: current cover in a ring that is lime while playing. */
@Composable
fun MiniBubble(state: NowPlayingUi?, hasOffer: Boolean, onExpand: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box {
        BubbleCover(state, onExpand)
        // Beside the round cover, which would clip it.
        if (hasOffer) {
            Box(
                Modifier.align(Alignment.TopEnd).size(16.dp)
                    .background(colors.secondary, CircleShape).border(2.dp, colors.surface, CircleShape),
            )
        }
    }
}

@Composable
private fun BubbleCover(state: NowPlayingUi?, onExpand: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.overlay_expand)
    Surface(
        onClick = onExpand,
        modifier = Modifier.fillMaxSize().semantics { contentDescription = label },
        shape = CircleShape,
        color = colors.surface,
        border = BorderStroke(3.dp, if (state?.isPlaying == true) colors.primary else colors.outline),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (state == null) {
                Icon(DbIcons.MiniBubble, contentDescription = null, tint = Color.Unspecified, modifier = Modifier.fillMaxSize(0.6f))
            } else {
                Artwork(
                    state.artworkSeed, Modifier.padding(5.dp).fillMaxSize(),
                    corner = MiniPlayerSize.BarHeight / 2, uri = state.artworkUri, bitmap = state.artwork,
                )
            }
        }
    }
}

/** Expanded state: a single row, so it covers as little of the map as possible. Touching anything else closes it. */
@Composable
fun MiniBar(
    state: NowPlayingUi?,
    connectivity: Connectivity,
    modifier: Modifier = Modifier,
    onOpenApp: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSave: () -> Unit,
    onPlayLocal: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth().height(MiniPlayerSize.BarHeight),
        shape = RoundedCornerShape(Dimens.CornerLarge),
        color = colors.surface,
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outline),
    ) {
        Row(
            Modifier.padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(onClickLabel = stringResource(R.string.overlay_open_app), onClick = onOpenApp)
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state == null) {
                    Text(stringResource(R.string.player_nothing), style = MaterialTheme.typography.titleSmall, maxLines = 2)
                } else {
                    Cover(state)
                    Column {
                        Text(state.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            state.artist ?: stringResource(R.string.unknown_artist), style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            ConnectivityBadge(connectivity, Modifier.padding(horizontal = 4.dp), compact = true)
            Control(DbIcons.SkipPrevious, R.string.action_previous, onPrevious, enabled = state?.canPrevious == true)
            PlayPauseButton(state?.isPlaying == true, onPlayPause, size = 56.dp, enabled = state?.canPlayPause != false)
            Control(DbIcons.SkipNext, R.string.action_next, onNext, enabled = state?.canNext == true)
            if (state?.suggestLocal == true) {
                // Takes the place of Save: without Internet this is the button that matters.
                DbIconButton(
                    DbIcons.SourceLocal, stringResource(R.string.action_play_offline), onPlayLocal,
                    active = true, size = Dimens.TouchMin, iconSize = 24.dp,
                )
            } else if (state?.sourceType == SourceType.EXTERNAL) {
                DbIconButton(
                    if (state.isSaved) DbIcons.Bookmark else DbIcons.BookmarkAdd,
                    stringResource(if (state.isSaved) R.string.action_track_saved else R.string.action_save_track),
                    onSave, active = state.isSaved, size = Dimens.TouchMin, iconSize = 24.dp,
                )
            }
        }
    }
}

@Composable
private fun Cover(state: NowPlayingUi) {
    val colors = MaterialTheme.colorScheme
    val tint = if (state.sourceType == SourceType.LOCAL) colors.primary else colors.secondary
    val badge = RoundedCornerShape(6.dp)
    Box {
        Artwork(state.artworkSeed, Modifier.size(Dimens.ListArt), corner = Dimens.CornerSmall, uri = state.artworkUri, bitmap = state.artwork)
        Surface(Modifier.align(Alignment.BottomStart).size(20.dp).border(1.dp, tint, badge), shape = badge, color = colors.background) {
            Icon(sourceIcon(state.sourceType, state.sourceApp), contentDescription = null, tint = tint, modifier = Modifier.padding(3.dp))
        }
    }
}

@Composable
private fun Control(icon: ImageVector, label: Int, onClick: () -> Unit, enabled: Boolean) =
    DbIconButton(icon, stringResource(label), onClick, enabled = enabled, filled = true, size = Dimens.TouchMin, iconSize = 26.dp)
