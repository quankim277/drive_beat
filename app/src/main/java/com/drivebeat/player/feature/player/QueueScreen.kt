package com.drivebeat.player.feature.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drivebeat.player.R
import com.drivebeat.player.playback.local.LocalPlaybackState
import com.drivebeat.player.ui.components.DbIconButton
import com.drivebeat.player.ui.components.EmptyState
import com.drivebeat.player.ui.icons.DbIcons
import com.drivebeat.player.ui.theme.Dimens
import com.drivebeat.player.ui.theme.TimeTextStyle

/** Current queue in list order; opens scrolled to the playing track. */
@Composable
fun QueueScreen(
    state: LocalPlaybackState,
    onPlay: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().padding(horizontal = Dimens.Gutter)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = Dimens.GapSmall),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.GapSmall),
        ) {
            DbIconButton(DbIcons.ArrowBack, stringResource(R.string.action_back), onBack)
            Text(stringResource(R.string.action_queue), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (state.shuffle) {
                Icon(DbIcons.Shuffle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.queue_shuffled), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (state.queue.isEmpty()) return@Column EmptyState(stringResource(R.string.player_nothing))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = rememberLazyListState(initialFirstVisibleItemIndex = (state.currentIndex - 1).coerceAtLeast(0)),
        ) {
            itemsIndexed(state.queue) { index, item ->
                val current = index == state.currentIndex
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.ListRow).clickable { onPlay(index) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Gap),
                ) {
                    if (current) {
                        Icon(
                            DbIcons.GraphicEq, contentDescription = stringResource(R.string.nav_player),
                            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.width(32.dp),
                        )
                    } else {
                        Text(
                            "${index + 1}", style = TimeTextStyle, textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(32.dp),
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            item.artist ?: stringResource(R.string.unknown_artist), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    DbIconButton(DbIcons.Close, stringResource(R.string.queue_remove), { onRemove(index) }, size = Dimens.TouchMin, iconSize = 22.dp)
                }
            }
        }
    }
}
