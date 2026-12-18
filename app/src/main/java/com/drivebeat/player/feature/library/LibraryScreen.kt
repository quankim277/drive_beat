package com.drivebeat.player.feature.library

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drivebeat.player.R
import com.drivebeat.player.core.format.formatDuration
import com.drivebeat.player.domain.model.Playlist
import com.drivebeat.player.domain.model.Track
import com.drivebeat.player.ui.components.Artwork
import com.drivebeat.player.ui.components.DbChip
import com.drivebeat.player.ui.components.DbIconButton
import com.drivebeat.player.ui.components.DbPillButton
import com.drivebeat.player.ui.components.EmptyState
import com.drivebeat.player.ui.icons.DbIcons
import com.drivebeat.player.ui.theme.Dimens
import com.drivebeat.player.ui.theme.TimeTextStyle

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    currentTrackId: Long?,
    onPlay: (List<Track>, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var addingTrack by remember { mutableStateOf<Track?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Playlist?>(null) }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let(viewModel::importFolder)
    }
    val onImport = {
        // Some stripped-down firmwares ship without a file picker.
        try { pickFolder.launch(null) } catch (_: ActivityNotFoundException) { }
    }

    BackHandler(enabled = ui.openPlaylist != null) { viewModel.closePlaylist() }

    Column(modifier.fillMaxSize().padding(horizontal = Dimens.Gutter)) {
        val open = ui.openPlaylist
        if (open != null) {
            PlaylistHeader(
                playlist = open,
                canPlay = ui.tracks.isNotEmpty(),
                onBack = viewModel::closePlaylist,
                onPlay = { onPlay(ui.tracks, 0) },
                onDelete = { deleting = open }.takeUnless { open.fromDrive },
            )
        } else {
            SearchRow(ui.query, viewModel::search, onImport)
            Row(
                modifier = Modifier.padding(vertical = Dimens.GapSmall),
                horizontalArrangement = Arrangement.spacedBy(Dimens.GapSmall),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LibraryTab.entries.forEach { tab ->
                    DbChip(stringResource(tab.label), ui.tab == tab) { viewModel.selectTab(tab) }
                }
                if (ui.tab == LibraryTab.PLAYLISTS) {
                    Spacer(Modifier.weight(1f))
                    DbPillButton(DbIcons.Add, stringResource(R.string.playlist_new), { creating = true })
                }
            }
        }

        if (open == null && ui.tab == LibraryTab.PLAYLISTS) {
            if (ui.playlists.isEmpty()) {
                EmptyState(stringResource(if (ui.query.isBlank()) R.string.playlists_empty else R.string.library_no_results))
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(ui.playlists, key = { it.id }) { p -> PlaylistRow(p) { viewModel.openPlaylist(p.id) } }
                }
            }
        } else if (ui.tracks.isEmpty()) {
            EmptyTracks(ui, viewModel, onImport)
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(ui.tracks, key = { _, t -> t.id }) { index, track ->
                    TrackRow(track, isCurrent = track.id == currentTrackId, onClick = { onPlay(ui.tracks, index) }) {
                        if (open != null && !open.fromDrive) {
                            DbIconButton(
                                DbIcons.Close, stringResource(R.string.playlist_remove_track),
                                { viewModel.removeFromPlaylist(open.id, track.id) }, size = Dimens.TouchMin, iconSize = 22.dp,
                            )
                        } else {
                            DbIconButton(
                                DbIcons.Add, stringResource(R.string.playlist_add), { addingTrack = track },
                                size = Dimens.TouchMin, iconSize = 24.dp,
                            )
                        }
                    }
                }
            }
        }
    }

    addingTrack?.let { track ->
        AddToPlaylistDialog(
            track = track,
            playlists = ui.playlists.filterNot { it.fromDrive },
            onAdd = { viewModel.addToPlaylist(it.id, track.id); addingTrack = null },
            onCreate = { name -> viewModel.createPlaylist(name, track.id); addingTrack = null },
            onDismiss = { addingTrack = null },
        )
    }
    if (creating) {
        NewPlaylistDialog(
            onCreate = { name -> viewModel.createPlaylist(name); creating = false },
            onDismiss = { creating = false },
        )
    }
    deleting?.let { p ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.playlist_delete),
            message = stringResource(R.string.playlist_delete_message, p.name),
            onConfirm = { viewModel.deletePlaylist(p.id); deleting = null },
            onDismiss = { deleting = null },
        )
    }
}

private val LibraryTab.label: Int
    get() = when (this) {
        LibraryTab.SONGS -> R.string.library_tab_songs
        LibraryTab.PLAYLISTS -> R.string.library_tab_playlists
        LibraryTab.FAVORITES -> R.string.library_tab_favorites
    }

@Composable
private fun SearchRow(query: String, onQuery: (String) -> Unit, onImport: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = Dimens.Gap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Gap),
    ) {
        SearchField(query, onQuery, Modifier.weight(1f))
        OutlinedButton(onClick = onImport, modifier = Modifier.height(Dimens.Touch)) {
            Icon(DbIcons.Add, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(stringResource(R.string.action_import), modifier = Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
internal fun SearchField(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    // Local copy: text fields must echo typing immediately, the filtered list may lag behind.
    var text by remember { mutableStateOf(query) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it; onQuery(it) },
        placeholder = { Text(stringResource(R.string.library_search_hint)) },
        leadingIcon = { Icon(DbIcons.Search, contentDescription = null) },
        trailingIcon = if (text.isEmpty()) null else {
            { DbIconButton(DbIcons.Close, stringResource(R.string.action_clear), { text = ""; onQuery("") }, size = Dimens.TouchMin, iconSize = 22.dp) }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        shape = RoundedCornerShape(Dimens.Corner),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = modifier.heightIn(min = Dimens.Touch),
    )
}

@Composable
private fun PlaylistHeader(playlist: Playlist, canPlay: Boolean, onBack: () -> Unit, onPlay: () -> Unit, onDelete: (() -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = Dimens.GapSmall),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.GapSmall),
    ) {
        DbIconButton(DbIcons.ArrowBack, stringResource(R.string.action_back), onBack)
        Column(Modifier.weight(1f)) {
            Text(playlist.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            SongCount(playlist)
        }
        if (canPlay) DbPillButton(DbIcons.Play, stringResource(R.string.playlist_play), onPlay)
        // A Drive playlist changes on the computer; deleting it here would undo nothing.
        if (onDelete != null) DbIconButton(DbIcons.Delete, stringResource(R.string.playlist_delete), onDelete)
    }
}

/** Explains why the list is empty and offers the matching next step. */
@Composable
private fun EmptyTracks(ui: LibraryUi, viewModel: LibraryViewModel, onImport: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            viewModel.refresh()
        } else if (activity?.shouldShowRequestPermissionRationale(viewModel.permissionName) == false) {
            // Denied for good: Android no longer shows the dialog, so open the app's settings page.
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
            )
        }
    }
    when {
        ui.query.isNotBlank() -> EmptyState(stringResource(R.string.library_no_results))
        ui.openPlaylist != null -> EmptyState(stringResource(R.string.playlist_empty))
        !ui.permissionGranted -> EmptyState(stringResource(R.string.library_need_permission)) {
            DbPillButton(DbIcons.CheckCircle, stringResource(R.string.action_grant), { askPermission.launch(viewModel.permissionName) })
        }
        ui.scanning -> EmptyState(stringResource(R.string.library_scanning))
        ui.tab == LibraryTab.FAVORITES -> EmptyState(stringResource(R.string.favorites_empty))
        else -> EmptyState(stringResource(R.string.library_empty)) {
            DbPillButton(DbIcons.Folder, stringResource(R.string.action_import), onImport)
        }
    }
}

@Composable
internal fun TrackRow(track: Track, isCurrent: Boolean, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.ListRow)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Gap),
    ) {
        Artwork(track.id.toInt(), Modifier.size(Dimens.ListArt), corner = Dimens.CornerSmall, uri = track.localUri)
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                track.artist ?: stringResource(R.string.unknown_artist),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (track.isFavorite) {
            Icon(
                DbIcons.Favorite,
                contentDescription = stringResource(R.string.action_favorite),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(formatDuration(track.durationMs), style = TimeTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        trailing()
    }
}

@Composable
private fun PlaylistRow(playlist: Playlist, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.ListRow).clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Gap),
    ) {
        Artwork(
            playlist.name.hashCode(), Modifier.size(Dimens.ListArt), corner = Dimens.CornerSmall,
            icon = if (playlist.fromDrive) DbIcons.Cloud else DbIcons.QueueMusic,
        )
        Column(Modifier.weight(1f)) {
            Text(playlist.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            SongCount(playlist)
        }
    }
}

/** Song count, and where a Drive playlist comes from: shown in words, not only by its icon. */
@Composable
private fun SongCount(playlist: Playlist) {
    val count = pluralStringResource(R.plurals.song_count, playlist.trackCount, playlist.trackCount)
    Text(
        if (playlist.fromDrive) stringResource(R.string.playlist_from_drive, count) else count,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
