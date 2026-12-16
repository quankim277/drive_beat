package com.drivebeat.player.feature.saved

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drivebeat.player.R
import com.drivebeat.player.core.format.searchKey
import com.drivebeat.player.domain.model.SavedTrack
import com.drivebeat.player.domain.model.SourceType
import com.drivebeat.player.domain.model.Track
import com.drivebeat.player.domain.model.suggestFiles
import com.drivebeat.player.feature.library.ConfirmDeleteDialog
import com.drivebeat.player.feature.library.SearchField
import com.drivebeat.player.feature.library.TrackRow
import com.drivebeat.player.ui.components.Artwork
import com.drivebeat.player.ui.components.DbIconButton
import com.drivebeat.player.ui.components.DbPillButton
import com.drivebeat.player.ui.components.EmptyState
import com.drivebeat.player.ui.components.StatusPill
import com.drivebeat.player.ui.icons.DbIcons
import com.drivebeat.player.ui.icons.sourceIcon
import com.drivebeat.player.ui.theme.Dimens
import java.text.DateFormat
import java.util.Date

/** Songs saved from other apps. Those linked to a local file can be played; the rest wait for a source. */
@Composable
fun SavedScreen(viewModel: SavedViewModel, onPlay: (List<Track>, Int) -> Unit, modifier: Modifier = Modifier) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var linkingId by rememberSaveable { mutableStateOf<Long?>(null) }
    val linking = ui.saved.find { it.id == linkingId }
    BackHandler(enabled = linking != null) { linkingId = null }
    when {
        ui.loading -> Unit
        linking != null -> LinkFileScreen(
            saved = linking,
            tracks = ui.tracks,
            onPick = { trackId ->
                viewModel.link(linking.id, trackId)
                linkingId = null
            },
            onBack = { linkingId = null },
            modifier = modifier,
        )
        ui.saved.isEmpty() -> EmptyState(stringResource(R.string.saved_empty), modifier)
        else -> SavedList(ui, onPlay, onLink = { linkingId = it }, onDelete = viewModel::delete, modifier)
    }
}

@Composable
private fun SavedList(ui: SavedUi, onPlay: (List<Track>, Int) -> Unit, onLink: (Long) -> Unit, onDelete: (Long) -> Unit, modifier: Modifier) {
    var deleting by remember { mutableStateOf<SavedTrack?>(null) }
    val dateFormat = DateFormat.getDateInstance(DateFormat.SHORT)
    LazyColumn(modifier.fillMaxSize().padding(horizontal = Dimens.Gutter)) {
        item {
            Text(
                stringResource(R.string.saved_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(vertical = Dimens.Gap),
            )
        }
        items(ui.saved, key = { it.id }) { s ->
            SavedRow(
                s, dateFormat.format(Date(s.savedAt)),
                onPlay = {
                    val playable = ui.playable
                    val index = playable.indexOfFirst { it.id == s.linkedTrackId }
                    if (index >= 0) onPlay(playable, index)
                },
                onLink = { onLink(s.id) },
                onDelete = { deleting = s },
            )
        }
    }
    deleting?.let { s ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.saved_delete),
            message = stringResource(R.string.saved_delete_message, s.title),
            onConfirm = { onDelete(s.id); deleting = null },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun SavedRow(s: SavedTrack, date: String, onPlay: () -> Unit, onLink: () -> Unit, onDelete: () -> Unit) {
    val linked = s.linkedTrackId != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.ListRow)
            .clickable(enabled = linked, onClickLabel = stringResource(R.string.action_play), onClick = onPlay)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.GapSmall),
    ) {
        Artwork(s.title.hashCode(), Modifier.size(Dimens.ListArt), corner = Dimens.CornerSmall, icon = sourceIcon(SourceType.EXTERNAL, s.sourceApp))
        Column(Modifier.weight(1f)) {
            Text(s.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(s.artist, stringResource(R.string.saved_from, s.sourceApp, date)).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (linked) {
            StatusPill(DbIcons.CheckCircle, stringResource(R.string.saved_status_linked), MaterialTheme.colorScheme.primary)
            DbIconButton(DbIcons.Link, stringResource(R.string.action_link_file), onLink, size = Dimens.TouchMin, iconSize = 22.dp)
        } else {
            StatusPill(DbIcons.Schedule, stringResource(R.string.saved_status_awaiting), MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onLink, modifier = Modifier.heightIn(min = Dimens.TouchMin)) {
                Icon(DbIcons.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.action_link_file), modifier = Modifier.padding(start = 4.dp))
            }
        }
        DbIconButton(DbIcons.Delete, stringResource(R.string.saved_delete), onDelete, size = Dimens.TouchMin, iconSize = 22.dp)
    }
}

/** Library list for choosing the file of [saved]; likely matches come first. */
@Composable
private fun LinkFileScreen(
    saved: SavedTrack,
    tracks: List<Track>,
    onPick: (Long?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val key = searchKey(query.trim())
    val suggested = remember(saved, tracks, key) { if (key.isEmpty()) suggestFiles(saved, tracks).take(5) else emptyList() }
    val others = remember(tracks, suggested, key) {
        if (key.isEmpty()) tracks - suggested.toSet()
        else tracks.filter { key in searchKey("${it.title} ${it.artist.orEmpty()}") }
    }
    Column(modifier.fillMaxSize().padding(horizontal = Dimens.Gutter)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Dimens.GapSmall),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.GapSmall),
        ) {
            DbIconButton(DbIcons.ArrowBack, stringResource(R.string.action_back), onBack)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.saved_link_title), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    listOfNotNull(saved.title, saved.artist).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (saved.linkedTrackId != null) DbPillButton(DbIcons.Close, stringResource(R.string.saved_unlink), { onPick(null) })
        }
        SearchField(query, { query = it }, Modifier.fillMaxWidth().padding(vertical = Dimens.GapSmall))
        if (suggested.isEmpty() && others.isEmpty()) {
            EmptyState(stringResource(R.string.library_no_results))
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                if (suggested.isNotEmpty()) {
                    item { ListLabel(R.string.saved_suggested) }
                    items(suggested, key = { it.id }) { t -> TrackRow(t, t.id == saved.linkedTrackId, { onPick(t.id) }) }
                    item { ListLabel(R.string.saved_all_files) }
                }
                items(others, key = { it.id }) { t -> TrackRow(t, t.id == saved.linkedTrackId, { onPick(t.id) }) }
            }
        }
    }
}

@Composable
private fun ListLabel(text: Int) = Text(
    stringResource(text),
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(vertical = Dimens.GapSmall),
)
