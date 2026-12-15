package com.drivebeat.player.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drivebeat.player.R
import com.drivebeat.player.core.format.formatDuration
import com.drivebeat.player.domain.model.Playlist
import com.drivebeat.player.domain.model.Track
import com.drivebeat.player.ui.components.Artwork
import com.drivebeat.player.ui.icons.DbIcons
import com.drivebeat.player.ui.theme.DbColors
import com.drivebeat.player.ui.theme.Dimens

private enum class LibraryTab { SONGS, PLAYLISTS, FAVORITES }

@Composable
fun LibraryScreen(
    tracks: List<Track>,
    playlists: List<Playlist>,
    favorites: Set<Long>,
    currentTrackId: Long?,
    onPlay: (Track) -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(LibraryTab.SONGS) }

    Column(modifier.fillMaxSize().padding(horizontal = Dimens.Gutter)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Dimens.Gap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Gap),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.library_search_hint)) },
                leadingIcon = { Icon(DbIcons.Search, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                shape = RoundedCornerShape(Dimens.Corner),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                modifier = Modifier.weight(1f).heightIn(min = Dimens.Touch),
            )
            OutlinedButton(onClick = onImport, modifier = Modifier.height(Dimens.Touch)) {
                Icon(DbIcons.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.action_import), modifier = Modifier.padding(start = 6.dp))
            }
        }
        Row(
            modifier = Modifier.padding(vertical = Dimens.GapSmall),
            horizontalArrangement = Arrangement.spacedBy(Dimens.GapSmall),
        ) {
            TabChip(stringResource(R.string.library_tab_songs), tab == LibraryTab.SONGS) { tab = LibraryTab.SONGS }
            TabChip(stringResource(R.string.library_tab_playlists), tab == LibraryTab.PLAYLISTS) { tab = LibraryTab.PLAYLISTS }
            TabChip(stringResource(R.string.library_tab_favorites), tab == LibraryTab.FAVORITES) { tab = LibraryTab.FAVORITES }
        }

        val q = query.trim()
        when (tab) {
            LibraryTab.PLAYLISTS -> {
                val shown = remember(q, playlists) { playlists.filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) } }
                LazyColumn(Modifier.fillMaxSize()) {
                    items(shown, key = { it.id }) { PlaylistRow(it) }
                }
            }
            else -> {
                val base = if (tab == LibraryTab.FAVORITES) tracks.filter { it.id in favorites } else tracks
                val shown = remember(q, base) {
                    base.filter { q.isEmpty() || it.title.contains(q, true) || it.artist.contains(q, true) }
                }
                if (shown.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.library_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(shown, key = { it.id }) { track ->
                            TrackRow(track, isCurrent = track.id == currentTrackId, onClick = { onPlay(track) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier.height(Dimens.TouchMin),
    )
}

@Composable
fun TrackRow(track: Track, isCurrent: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.ListRow)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Gap),
    ) {
        Artwork(track.id.toInt(), Modifier.size(Dimens.ListArt), corner = Dimens.CornerSmall)
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(track.artist, track.album).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (track.isOfflineReady) {
            Icon(
                DbIcons.CheckCircle,
                contentDescription = stringResource(R.string.badge_offline_ready),
                tint = DbColors.Online,
                modifier = Modifier.size(20.dp),
            )
        } else {
            Icon(
                DbIcons.Cloud,
                contentDescription = stringResource(R.string.source_online),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            formatDuration(track.durationMs),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlaylistRow(playlist: Playlist) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.ListRow).clickable { }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Gap),
    ) {
        Artwork(playlist.name.hashCode(), Modifier.size(Dimens.ListArt), corner = Dimens.CornerSmall, icon = DbIcons.QueueMusic)
        Column(Modifier.weight(1f)) {
            Text(playlist.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                pluralStringResource(R.plurals.song_count, playlist.trackCount, playlist.trackCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
