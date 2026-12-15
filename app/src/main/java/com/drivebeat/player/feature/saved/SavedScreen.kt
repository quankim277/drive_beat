package com.drivebeat.player.feature.saved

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drivebeat.player.R
import com.drivebeat.player.domain.model.SourceType
import com.drivebeat.player.domain.model.ResolutionStatus
import com.drivebeat.player.domain.model.SavedTrack
import com.drivebeat.player.ui.components.Artwork
import com.drivebeat.player.ui.components.EmptyState
import com.drivebeat.player.ui.components.StatusPill
import com.drivebeat.player.ui.icons.DbIcons
import com.drivebeat.player.ui.icons.sourceIcon
import com.drivebeat.player.ui.theme.Dimens
import java.text.DateFormat
import java.util.Date

@Composable
fun SavedScreen(saved: List<SavedTrack>, modifier: Modifier = Modifier) {
    if (saved.isEmpty()) return EmptyState(stringResource(R.string.saved_empty), modifier)
    val dateFormat = DateFormat.getDateInstance(DateFormat.SHORT)
    LazyColumn(modifier.fillMaxSize().padding(horizontal = Dimens.Gutter)) {
        item {
            Text(
                stringResource(R.string.saved_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(vertical = Dimens.Gap),
            )
        }
        items(saved, key = { it.id }) { s -> SavedRow(s, dateFormat.format(Date(s.savedAt))) }
    }
}

@Composable
private fun SavedRow(s: SavedTrack, date: String) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.ListRow).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Gap),
    ) {
        Artwork(s.title.hashCode(), Modifier.size(Dimens.ListArt), corner = Dimens.CornerSmall, icon = sourceIcon(SourceType.EXTERNAL, s.sourceApp))
        Column(Modifier.weight(1f)) {
            Text(s.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${s.artist} · " + stringResource(R.string.saved_from, s.sourceApp, date),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        when (s.resolutionStatus) {
            ResolutionStatus.LINKED ->
                StatusPill(DbIcons.CheckCircle, stringResource(R.string.saved_status_linked), MaterialTheme.colorScheme.primary)
            ResolutionStatus.AWAITING_SOURCE -> {
                StatusPill(DbIcons.Schedule, stringResource(R.string.saved_status_awaiting), MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { }, modifier = Modifier.heightIn(min = Dimens.TouchMin)) {
                    Icon(DbIcons.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.action_link_file), modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
    }
}
