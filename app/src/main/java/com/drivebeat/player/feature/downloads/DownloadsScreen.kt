package com.drivebeat.player.feature.downloads

import android.content.ActivityNotFoundException
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drivebeat.player.R
import com.drivebeat.player.data.drive.DriveAutoMode
import com.drivebeat.player.data.drive.DriveError
import com.drivebeat.player.data.drive.resumesByItself
import com.drivebeat.player.domain.model.Connectivity
import com.drivebeat.player.ui.components.DbChip
import com.drivebeat.player.ui.components.DbPillButton
import com.drivebeat.player.ui.components.SectionCard
import com.drivebeat.player.ui.components.StatusPill
import com.drivebeat.player.ui.icons.DbIcons
import com.drivebeat.player.ui.theme.DbColors
import com.drivebeat.player.ui.theme.Dimens

/** The Downloads tab: connecting Google Drive, then the state of the one-way sync. */
@Composable
fun DownloadsScreen(viewModel: DriveViewModel, modifier: Modifier = Modifier) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshFreeSpace()
        onPauseOrDispose { }
    }
    // Free space changes while songs come in.
    LaunchedEffect(ui.status.running) { viewModel.refreshFreeSpace() }

    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = Dimens.Gutter),
        verticalArrangement = Arrangement.spacedBy(Dimens.Gap),
    ) {
        item { Spacer(Modifier.heightIn(min = 4.dp)) }
        when (ui.step) {
            DriveStep.LOADING -> Unit
            DriveStep.NEED_KEY -> item { KeyCard(ui.keyError, viewModel) }
            DriveStep.NEED_FOLDER -> item { FolderCard(ui, viewModel) }
            DriveStep.READY -> {
                item { SyncCard(ui, viewModel) }
                item { AutoCard(ui.autoMode, viewModel::setAutoMode) }
                item { ConnectionCard(ui, viewModel) }
            }
        }
        item { Spacer(Modifier.heightIn(min = 4.dp)) }
    }
}

@Composable
private fun KeyCard(keyError: Boolean, viewModel: DriveViewModel) {
    val pickKey = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importKey)
    }
    SectionCard(stringResource(R.string.drive_title)) {
        CardBody {
            Hint(stringResource(R.string.drive_intro), primary = true)
            Hint(stringResource(R.string.drive_key_hint))
            if (keyError) ErrorText(stringResource(R.string.drive_key_error))
            Buttons {
                DbPillButton(DbIcons.Folder, stringResource(R.string.drive_pick_key), {
                    // Many file managers label a .json file as a generic binary or text file.
                    try {
                        pickKey.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*"))
                    } catch (_: ActivityNotFoundException) {
                    }
                }, highlighted = true)
            }
        }
    }
}

@Composable
private fun FolderCard(ui: DriveUi, viewModel: DriveViewModel) {
    var disconnecting by remember { mutableStateOf(false) }
    SectionCard(stringResource(R.string.drive_choose_folder)) {
        CardBody {
            ui.accountEmail?.let { Hint(stringResource(R.string.drive_share_hint, it)) }
            if (ui.changingFolder) Hint(stringResource(R.string.drive_change_folder_hint)) else Hint(stringResource(R.string.drive_delete_key_hint))
            val choice = ui.choice
            when {
                choice.loading -> Hint(stringResource(R.string.drive_loading_folders))
                choice.error != null -> ErrorText(errorText(choice.error))
                choice.folders.isEmpty() -> Hint(stringResource(R.string.drive_no_folders))
            }
        }
        // A short list in practice: only folders shared with this one account.
        for (folder in ui.choice.folders) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.Touch)
                    .clickable { viewModel.chooseFolder(folder) }
                    .padding(horizontal = Dimens.Gutter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.Gap),
            ) {
                Icon(DbIcons.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text(folder.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (folder.id == ui.folder?.id) Icon(DbIcons.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
        CardBody {
            Buttons {
                DbPillButton(DbIcons.Refresh, stringResource(R.string.action_reload), viewModel::loadFolders)
                if (ui.changingFolder) DbPillButton(DbIcons.Close, stringResource(R.string.action_cancel), viewModel::cancelChangeFolder)
                Spacer(Modifier.weight(1f))
                DbPillButton(DbIcons.CloudOff, stringResource(R.string.drive_disconnect), { disconnecting = true })
            }
        }
    }
    if (disconnecting) DisconnectDialog(viewModel) { disconnecting = false }
}

@Composable
private fun SyncCard(ui: DriveUi, viewModel: DriveViewModel) {
    val context = LocalContext.current
    fun size(bytes: Long) = Formatter.formatShortFileSize(context, bytes)
    val status = ui.status
    val last = status.last
    val online = ui.connectivity == Connectivity.ONLINE
    SectionCard(null) {
        CardBody {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.GapSmall)) {
                Icon(DbIcons.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(24.dp))
                Text(
                    ui.folder?.name.orEmpty(), style = MaterialTheme.typography.titleLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                StatePill(ui)
            }
            if (status.running) {
                if (status.totalFiles == 0) {
                    Hint(stringResource(R.string.drive_checking))
                } else {
                    Hint(stringResource(R.string.drive_progress, status.doneFiles, status.totalFiles, size(status.doneBytes), size(status.totalBytes)))
                    LinearProgressIndicator(
                        progress = { if (status.totalBytes > 0) (status.doneBytes.toFloat() / status.totalBytes).coerceIn(0f, 1f) else 0f },
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else if (last != null) {
                val at = DateUtils.formatDateTime(context, last.finishedAtMs, DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)
                Hint(stringResource(R.string.drive_last, at, last.downloaded, last.deleted))
                if (last.failed > 0) Hint(pluralStringResource(R.plurals.drive_failed_files, last.failed, last.failed))
                when (last.error) {
                    null -> Unit
                    DriveError.NEEDS_CONFIRM -> Hint(stringResource(R.string.drive_confirm, size(last.pendingBytes)), primary = true)
                    else -> ErrorText(errorText(last.error))
                }
            }
            if (!online && !status.running) Hint(stringResource(R.string.drive_offline_hint))
            Buttons {
                when {
                    status.running -> DbPillButton(DbIcons.Close, stringResource(R.string.drive_stop), viewModel::stop)
                    last?.error == DriveError.NEEDS_CONFIRM -> {
                        DbPillButton(DbIcons.Download, stringResource(R.string.drive_confirm_action), { viewModel.syncNow(confirmLarge = true) }, highlighted = true)
                        DbPillButton(DbIcons.Refresh, stringResource(R.string.drive_sync_now), { viewModel.syncNow() })
                    }
                    else -> DbPillButton(DbIcons.Refresh, stringResource(R.string.drive_sync_now), { viewModel.syncNow() }, highlighted = online)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    stringResource(R.string.downloads_free, size(ui.freeBytes)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Always words plus an icon, never colour alone. */
@Composable
private fun StatePill(ui: DriveUi) {
    val status = ui.status
    val error = status.last?.error
    val (icon, text, color) = when {
        status.running -> Triple(DbIcons.Refresh, R.string.drive_state_running, MaterialTheme.colorScheme.secondary)
        ui.connectivity != Connectivity.ONLINE -> Triple(DbIcons.CloudOff, R.string.drive_state_offline, DbColors.TextSecondary)
        error == DriveError.NEEDS_CONFIRM -> Triple(DbIcons.Schedule, R.string.drive_state_confirm, MaterialTheme.colorScheme.secondary)
        error.resumesByItself() -> Triple(DbIcons.Schedule, R.string.drive_state_resume, MaterialTheme.colorScheme.secondary)
        error != null && error != DriveError.REMOTE_EMPTY -> Triple(DbIcons.Error, R.string.drive_state_error, DbColors.Error)
        status.last != null -> Triple(DbIcons.CheckCircle, R.string.drive_state_ok, MaterialTheme.colorScheme.primary)
        else -> Triple(DbIcons.Schedule, R.string.drive_state_never, DbColors.TextSecondary)
    }
    StatusPill(icon, stringResource(text), color)
}

@Composable
private fun AutoCard(mode: DriveAutoMode, onMode: (DriveAutoMode) -> Unit) {
    SectionCard(stringResource(R.string.drive_auto_title)) {
        CardBody {
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.GapSmall)) {
                DbChip(stringResource(R.string.drive_auto_off), mode == DriveAutoMode.OFF) { onMode(DriveAutoMode.OFF) }
                DbChip(stringResource(R.string.drive_auto_unmetered), mode == DriveAutoMode.UNMETERED) { onMode(DriveAutoMode.UNMETERED) }
                DbChip(stringResource(R.string.drive_auto_always), mode == DriveAutoMode.ALWAYS) { onMode(DriveAutoMode.ALWAYS) }
            }
            Hint(stringResource(R.string.drive_auto_hint))
        }
    }
}

@Composable
private fun ConnectionCard(ui: DriveUi, viewModel: DriveViewModel) {
    var disconnecting by remember { mutableStateOf(false) }
    SectionCard(stringResource(R.string.drive_title)) {
        CardBody {
            ui.accountEmail?.let { Hint(stringResource(R.string.drive_account, it)) }
            Buttons {
                DbPillButton(DbIcons.Folder, stringResource(R.string.drive_change_folder), viewModel::changeFolder)
                DbPillButton(DbIcons.CloudOff, stringResource(R.string.drive_disconnect), { disconnecting = true })
            }
        }
    }
    if (disconnecting) DisconnectDialog(viewModel) { disconnecting = false }
}

@Composable
private fun DisconnectDialog(viewModel: DriveViewModel, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.drive_disconnect_title), style = MaterialTheme.typography.titleLarge) },
        text = { Text(stringResource(R.string.drive_disconnect_message), style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Row {
                DialogButton(stringResource(R.string.drive_remove_music), DbColors.Error) { viewModel.disconnect(removeMusic = true); onDismiss() }
                DialogButton(stringResource(R.string.drive_keep_music), MaterialTheme.colorScheme.primary) { viewModel.disconnect(removeMusic = false); onDismiss() }
            }
        },
        dismissButton = { DialogButton(stringResource(R.string.action_cancel), MaterialTheme.colorScheme.onSurfaceVariant, onDismiss) },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

@Composable
private fun DialogButton(label: String, color: Color, onClick: () -> Unit) =
    TextButton(onClick = onClick, modifier = Modifier.heightIn(min = Dimens.TouchMin)) {
        Text(label, color = color, style = MaterialTheme.typography.labelLarge)
    }

@Composable
private fun CardBody(content: @Composable () -> Unit) =
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Dimens.Gutter, vertical = Dimens.GapSmall),
        verticalArrangement = Arrangement.spacedBy(Dimens.GapSmall),
    ) { content() }

@Composable
private fun Buttons(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) =
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.GapSmall),
        content = content,
    )

@Composable
private fun Hint(text: String, primary: Boolean = false) = Text(
    text,
    style = if (primary) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
    color = if (primary) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun ErrorText(text: String) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Icon(DbIcons.Error, contentDescription = null, tint = DbColors.Error, modifier = Modifier.size(18.dp))
    Text(text, style = MaterialTheme.typography.bodySmall, color = DbColors.Error)
}

@Composable
private fun errorText(error: DriveError): String = stringResource(
    when (error) {
        DriveError.NOT_SET_UP -> R.string.drive_err_not_set_up
        DriveError.BAD_KEY -> R.string.drive_err_bad_key
        DriveError.AUTH -> R.string.drive_err_auth
        DriveError.FOLDER_GONE -> R.string.drive_err_folder_gone
        DriveError.NETWORK -> R.string.drive_err_network
        DriveError.INTERRUPTED -> R.string.drive_err_interrupted
        DriveError.HTTP -> R.string.drive_err_http
        DriveError.NO_SPACE -> R.string.drive_err_no_space
        DriveError.BAD_FILE -> R.string.drive_err_bad_file
        DriveError.REMOTE_EMPTY -> R.string.drive_err_remote_empty
        // Shown by the confirm button instead.
        DriveError.NEEDS_CONFIRM -> R.string.drive_state_confirm
    },
)
