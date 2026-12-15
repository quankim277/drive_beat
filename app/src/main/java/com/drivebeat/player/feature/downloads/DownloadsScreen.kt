package com.drivebeat.player.feature.downloads

import android.os.StatFs
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drivebeat.player.R
import com.drivebeat.player.domain.model.Download
import com.drivebeat.player.domain.model.DownloadStatus
import com.drivebeat.player.ui.components.DbIconButton
import com.drivebeat.player.ui.components.EmptyState
import com.drivebeat.player.ui.components.StatusPill
import com.drivebeat.player.ui.icons.DbIcons
import com.drivebeat.player.ui.theme.DbColors
import com.drivebeat.player.ui.theme.Dimens

@Composable
fun DownloadsScreen(downloads: List<Download>, modifier: Modifier = Modifier) {
    if (downloads.isEmpty()) return EmptyState(stringResource(R.string.downloads_empty), modifier)
    val context = LocalContext.current
    val free = remember {
        Formatter.formatShortFileSize(context, StatFs(context.filesDir.path).availableBytes)
    }
    LazyColumn(modifier.fillMaxSize().padding(horizontal = Dimens.Gutter)) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(vertical = Dimens.Gap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.downloads_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text(
                    stringResource(R.string.downloads_free, free),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(downloads, key = { it.id }) { DownloadRow(it) }
    }
}

@Composable
private fun DownloadRow(d: Download) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.ListRow).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Gap),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(d.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                d.artist, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (d.status == DownloadStatus.DOWNLOADING) {
                LinearProgressIndicator(
                    progress = { d.progress },
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        when (d.status) {
            DownloadStatus.PENDING -> {
                StatusPill(DbIcons.Schedule, stringResource(R.string.dl_pending), DbColors.TextSecondary)
                DbIconButton(DbIcons.Close, stringResource(R.string.action_cancel), {})
            }
            DownloadStatus.DOWNLOADING -> {
                StatusPill(DbIcons.Download, stringResource(R.string.dl_downloading, (d.progress * 100).toInt()), MaterialTheme.colorScheme.secondary)
                DbIconButton(DbIcons.Close, stringResource(R.string.action_cancel), {})
            }
            DownloadStatus.COMPLETED -> {
                StatusPill(DbIcons.CheckCircle, stringResource(R.string.dl_completed), MaterialTheme.colorScheme.primary)
                DbIconButton(DbIcons.Delete, stringResource(R.string.action_delete), {})
            }
            DownloadStatus.FAILED -> {
                StatusPill(DbIcons.Error, stringResource(R.string.dl_failed, d.error.orEmpty()), DbColors.Error)
                DbIconButton(DbIcons.Refresh, stringResource(R.string.action_retry), {})
                DbIconButton(DbIcons.Delete, stringResource(R.string.action_delete), {})
            }
        }
    }
}
