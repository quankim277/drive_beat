package com.drivebeat.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.drivebeat.player.R
import com.drivebeat.player.domain.model.Connectivity
import com.drivebeat.player.ui.icons.DbIcons
import com.drivebeat.player.ui.theme.ArtworkGradients
import com.drivebeat.player.ui.theme.DbColors
import com.drivebeat.player.ui.theme.Dimens
import kotlin.math.absoluteValue

/** Offline-safe artwork: a muted gradient picked from [seed] with a music-note glyph. */
@Composable
fun Artwork(seed: Int, modifier: Modifier = Modifier, corner: Dp = Dimens.Corner, icon: ImageVector = DbIcons.MusicNote) {
    val (top, bottom) = ArtworkGradients[seed.absoluteValue % ArtworkGradients.size]
    BoxWithGlyph(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(listOf(top, bottom))),
        icon = icon,
    )
}

@Composable
private fun BoxWithGlyph(modifier: Modifier, icon: ImageVector) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.28f),
            modifier = Modifier.fillMaxSize(0.38f),
        )
    }
}

/** ONLINE / OFFLINE / NO INTERNET — icon + text + colour, never colour alone. */
@Composable
fun ConnectivityBadge(connectivity: Connectivity, modifier: Modifier = Modifier, compact: Boolean = false) {
    val (icon, color, label) = when (connectivity) {
        Connectivity.ONLINE -> Triple(DbIcons.Cloud, DbColors.Online, stringResource(R.string.status_online))
        Connectivity.NO_INTERNET -> Triple(
            DbIcons.WifiOff, DbColors.Offline,
            stringResource(if (compact) R.string.status_no_internet_short else R.string.status_no_internet),
        )
        Connectivity.OFFLINE -> Triple(DbIcons.CloudOff, DbColors.Offline, stringResource(R.string.status_offline))
    }
    if (compact) {
        Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
        }
    } else {
        Row(
            modifier
                .clip(CircleShape)
                .background(color.copy(alpha = 0.14f))
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = color)
        }
    }
}

/** Small status pill (icon + text). */
@Composable
fun StatusPill(icon: ImageVector, text: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

/**
 * 56dp icon button. [active] draws a subtle filled circle so toggle state is not colour-only.
 */
@Composable
fun DbIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean? = null,
    size: Dp = Dimens.Touch,
    iconSize: Dp = 28.dp,
) {
    val isActive = active == true
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .size(size)
            .semantics {
                if (active != null) {
                    role = Role.Switch
                    stateDescription = if (isActive) "on" else "off"
                }
            },
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            contentColor = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            disabledContentColor = DbColors.TextDisabled,
        ),
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun PlayPauseButton(isPlaying: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = Dimens.PlayButton) {
    FilledIconButton(
        onClick = onClick,
        modifier = modifier.size(size),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        Icon(
            imageVector = if (isPlaying) DbIcons.Pause else DbIcons.Play,
            contentDescription = stringResource(if (isPlaying) R.string.action_pause else R.string.action_play),
            modifier = Modifier.size(size * 0.5f),
        )
    }
}

/** Rounded card section with an optional title. */
@Composable
fun SectionCard(title: String?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.Corner),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(Modifier.padding(vertical = Dimens.GapSmall)) {
            if (title != null) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = Dimens.Gutter, vertical = Dimens.GapSmall),
                )
            }
            content()
        }
    }
}
