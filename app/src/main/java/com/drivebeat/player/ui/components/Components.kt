package com.drivebeat.player.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.drivebeat.player.R
import com.drivebeat.player.data.source.ArtworkLoader
import com.drivebeat.player.domain.model.Connectivity
import com.drivebeat.player.ui.icons.DbIcons
import com.drivebeat.player.ui.theme.ArtworkGradients
import com.drivebeat.player.ui.theme.DbColors
import com.drivebeat.player.ui.theme.Dimens
import kotlin.math.absoluteValue

/** Null in previews, where only the placeholder is drawn. */
val LocalArtworkLoader = staticCompositionLocalOf<ArtworkLoader?> { null }

/** [bitmap] if given, or the cover embedded in the file at [uri]; otherwise a muted gradient picked from [seed] with a glyph. */
@Composable
fun Artwork(
    seed: Int,
    modifier: Modifier = Modifier,
    corner: Dp = Dimens.Corner,
    icon: ImageVector = DbIcons.MusicNote,
    uri: String? = null,
    bitmap: Bitmap? = null,
) {
    val loader = LocalArtworkLoader.current
    val (top, bottom) = ArtworkGradients[seed.absoluteValue % ArtworkGradients.size]
    BoxWithConstraints(
        modifier.clip(RoundedCornerShape(corner)).background(Brush.linearGradient(listOf(top, bottom))),
        contentAlignment = Alignment.Center,
    ) {
        val sizePx = constraints.maxWidth
        val image by produceState(uri?.let { loader?.cached(it, sizePx) }, uri, sizePx, loader) {
            value = if (uri == null) null else loader?.load(uri, sizePx)
        }
        val given = remember(bitmap) { bitmap?.asImageBitmap() }
        when (val cover = given ?: image) {
            null -> Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.28f), modifier = Modifier.fillMaxSize(0.38f))
            else -> Image(cover, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

/** Centered message with an optional action below it. */
@Composable
fun EmptyState(message: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Column(
        modifier.fillMaxSize().padding(Dimens.GapLarge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.Gap, Alignment.CenterVertically),
    ) {
        Text(
            message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        action()
    }
}

/** ONLINE / OFFLINE / NO INTERNET — icon + text + colour, never colour alone. Display only, not a toggle. */
@Composable
fun ConnectivityBadge(connectivity: Connectivity, modifier: Modifier = Modifier, compact: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val online = connectivity == Connectivity.ONLINE
    val icon = when (connectivity) {
        Connectivity.ONLINE -> DbIcons.Cloud
        Connectivity.NO_INTERNET -> DbIcons.WifiOff
        Connectivity.OFFLINE -> DbIcons.CloudOff
    }
    val label = stringResource(
        when (connectivity) {
            Connectivity.ONLINE -> R.string.status_online
            Connectivity.NO_INTERNET -> if (compact) R.string.status_no_internet_short else R.string.status_no_internet
            Connectivity.OFFLINE -> R.string.status_offline
        },
    )
    if (compact) {
        val tint = if (online) colors.secondary else colors.onSurfaceVariant
        Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
        }
    } else {
        val content = if (online) colors.onSecondaryContainer else colors.onSurface
        Row(
            modifier
                .height(Dimens.Chip)
                .clip(CircleShape)
                .background(if (online) colors.secondaryContainer else colors.surfaceContainerHighest)
                .border(1.dp, if (online) colors.secondary else colors.outline, CircleShape)
                .padding(horizontal = 12.dp)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = content, maxLines = 1)
        }
    }
}

/** Pill chip for tabs and options. Drawn 40dp high, touch target 48dp. */
@Composable
fun DbChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outlineVariant),
    ) {
        Box(Modifier.height(Dimens.Chip).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

/** 48dp pill button with icon + label (secondary actions on the player). [highlighted] marks the suggested one. */
@Composable
fun DbPillButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, highlighted: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = if (highlighted) colors.primaryContainer else colors.surfaceContainerHigh,
        contentColor = if (highlighted) colors.onPrimaryContainer else colors.onSurface,
        border = BorderStroke(1.dp, if (highlighted) colors.primary else colors.outlineVariant),
    ) {
        Row(
            Modifier.height(Dimens.TouchMin).padding(horizontal = Dimens.Gutter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.GapSmall),
        ) {
            Icon(icon, contentDescription = null, tint = if (highlighted) colors.primary else colors.secondary, modifier = Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Thin 8dp track with a round thumb; the touch area stays 48dp high. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DbSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    steps: Int = 0,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = SliderDefaults.colors(
        activeTrackColor = scheme.primary,
        inactiveTrackColor = scheme.surfaceContainerHighest,
        disabledActiveTrackColor = DbColors.TextDisabled,
        disabledInactiveTrackColor = scheme.surfaceContainerHigh,
    )
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.height(Dimens.TouchMin),
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        steps = steps,
        valueRange = valueRange,
        thumb = {
            Box(
                Modifier
                    .size(22.dp)
                    .background(scheme.background, CircleShape)
                    .padding(3.dp)
                    .background(if (enabled) scheme.primary else DbColors.TextDisabled, CircleShape),
            )
        },
        track = { state ->
            SliderDefaults.Track(
                sliderState = state,
                modifier = Modifier.height(8.dp),
                enabled = enabled,
                colors = colors,
                drawStopIndicator = null,
                thumbTrackGapSize = 0.dp,
                trackInsideCornerSize = 0.dp,
            )
        },
    )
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
 * [filled] gives it a permanent dark disc + hairline (transport and utility buttons).
 */
@Composable
fun DbIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean? = null,
    filled: Boolean = false,
    size: Dp = Dimens.Touch,
    iconSize: Dp = 28.dp,
) {
    val isActive = active == true
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .size(size)
            .then(if (filled) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape) else Modifier)
            .semantics {
                if (active != null) {
                    role = Role.Switch
                    stateDescription = if (isActive) "on" else "off"
                }
            },
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = when {
                isActive -> MaterialTheme.colorScheme.primaryContainer
                filled -> MaterialTheme.colorScheme.surfaceContainerHigh
                else -> Color.Transparent
            },
            contentColor = when {
                isActive -> MaterialTheme.colorScheme.primary
                active == false && !filled -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.onSurface
            },
            disabledContainerColor = if (filled) MaterialTheme.colorScheme.surfaceContainerLow else Color.Transparent,
            disabledContentColor = DbColors.TextDisabled,
        ),
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun PlayPauseButton(isPlaying: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = Dimens.PlayButton, enabled: Boolean = true) {
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(size),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledContentColor = DbColors.TextDisabled,
        ),
    ) {
        Icon(
            imageVector = if (isPlaying) DbIcons.Pause else DbIcons.Play,
            contentDescription = stringResource(if (isPlaying) R.string.action_pause else R.string.action_play),
            modifier = Modifier.size(size * 0.56f),
        )
    }
}

/** Rounded card section with an optional title. */
@Composable
fun SectionCard(title: String?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.CornerLarge),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
