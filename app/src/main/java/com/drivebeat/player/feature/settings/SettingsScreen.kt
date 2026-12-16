package com.drivebeat.player.feature.settings

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drivebeat.player.R
import com.drivebeat.player.core.locale.AppLocale
import com.drivebeat.player.domain.model.BubbleSize
import com.drivebeat.player.domain.model.PlaybackMode
import com.drivebeat.player.service.MediaListenerService
import com.drivebeat.player.ui.components.DbChip
import com.drivebeat.player.ui.components.DbPillButton
import com.drivebeat.player.ui.components.DbSlider
import com.drivebeat.player.ui.components.SectionCard
import com.drivebeat.player.ui.icons.DbIcons
import com.drivebeat.player.ui.theme.Dimens
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, language: String, onLanguage: (String) -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.settings.collectAsStateWithLifecycle()
    val externalAccess by viewModel.hasExternalAccess.collectAsStateWithLifecycle()
    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = Dimens.Gutter),
        verticalArrangement = Arrangement.spacedBy(Dimens.Gap),
    ) {
        item { Spacer8() }
        item {
            SectionCard(stringResource(R.string.settings_playback)) {
                ModeRow(PlaybackMode.SMART, R.string.mode_smart, R.string.mode_smart_desc, state.mode, viewModel::setMode)
                ModeRow(PlaybackMode.OFFLINE_ONLY, R.string.mode_offline, R.string.mode_offline_desc, state.mode, viewModel::setMode)
                ModeRow(PlaybackMode.EXTERNAL_CONTROL, R.string.mode_external, R.string.mode_external_desc, state.mode, viewModel::setMode)
                SwitchRow(
                    stringResource(R.string.settings_autoplay),
                    stringResource(R.string.settings_autoplay_desc),
                    state.autoplayOnBoot,
                    viewModel::setAutoplayOnBoot,
                )
            }
        }
        item {
            SectionCard(stringResource(R.string.settings_external)) { ExternalAccessRow(externalAccess) }
        }
        item {
            SectionCard(stringResource(R.string.settings_overlay)) {
                SwitchRow(stringResource(R.string.settings_overlay_enable), null, state.overlayEnabled, viewModel::setOverlayEnabled)
                if (state.overlayEnabled) OverlayPermissionRow()
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Touch).padding(horizontal = Dimens.Gutter),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Gap),
                ) {
                    Text(
                        stringResource(R.string.settings_bubble_size),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    DbChip(stringResource(R.string.bubble_small), state.bubbleSize == BubbleSize.SMALL) { viewModel.setBubbleSize(BubbleSize.SMALL) }
                    DbChip(stringResource(R.string.bubble_large), state.bubbleSize == BubbleSize.LARGE) { viewModel.setBubbleSize(BubbleSize.LARGE) }
                }
                Column(Modifier.padding(horizontal = Dimens.Gutter)) {
                    Text(
                        stringResource(R.string.settings_overlay_collapse, state.overlayCollapseSec),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    DbSlider(
                        value = state.overlayCollapseSec.toFloat(),
                        onValueChange = { viewModel.setOverlayCollapseSec(it.roundToInt()) },
                        valueRange = 5f..10f,
                        steps = 4,
                        enabled = state.overlayEnabled,
                        modifier = Modifier.heightIn(min = Dimens.TouchMin),
                    )
                }
            }
        }
        item {
            SectionCard(stringResource(R.string.settings_language)) {
                RadioRow(stringResource(R.string.lang_vi), null, language == AppLocale.VI) { onLanguage(AppLocale.VI) }
                RadioRow(stringResource(R.string.lang_en), null, language == AppLocale.EN) { onLanguage(AppLocale.EN) }
            }
        }
        item { Spacer8() }
    }
}

/** Only visible while the system permission is missing; checked again on every return to the app. */
@Composable
private fun OverlayPermissionRow() {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    LifecycleResumeEffect(context) {
        granted = Settings.canDrawOverlays(context)
        onPauseOrDispose { }
    }
    if (granted) return
    PermissionRow(
        stringResource(R.string.overlay_permission_hint),
        listOf(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", context.packageName, null))),
    )
}

@Composable
private fun ExternalAccessRow(granted: Boolean) {
    if (granted) {
        return Text(
            stringResource(R.string.external_access_on),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = Dimens.Gutter, vertical = Dimens.GapSmall),
        )
    }
    val listener = ComponentName(LocalContext.current, MediaListenerService::class.java).flattenToString()
    PermissionRow(
        stringResource(R.string.external_access_hint),
        listOfNotNull(
            // Straight to DriveBeat's own switch where the firmware has that screen, else the list of apps.
            if (Build.VERSION.SDK_INT >= 30) {
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listener)
            } else {
                null
            },
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
        ),
    )
}

/** Explains a missing permission; the button opens the first of [screens] this firmware has. */
@Composable
private fun PermissionRow(hint: String, screens: List<Intent>) {
    val context = LocalContext.current
    val noScreen = stringResource(R.string.permission_missing_screen)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.Gutter, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Gap),
    ) {
        Text(
            hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        DbPillButton(DbIcons.OpenInNew, stringResource(R.string.action_grant), {
            if (screens.none { runCatching { context.startActivity(it) }.isSuccess }) {
                Toast.makeText(context, noScreen, Toast.LENGTH_LONG).show()
            }
        })
    }
}

@Composable
private fun Spacer8() = androidx.compose.foundation.layout.Spacer(Modifier.heightIn(min = 4.dp))

@Composable
private fun ModeRow(mode: PlaybackMode, title: Int, desc: Int, selected: PlaybackMode, onSelect: (PlaybackMode) -> Unit) =
    RadioRow(stringResource(title), stringResource(desc), selected == mode) { onSelect(mode) }

@Composable
private fun RadioRow(title: String, subtitle: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.Touch)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = Dimens.Gutter, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Gap),
    ) {
        RadioButton(selected = selected, onClick = null)
        TitleSubtitle(title, subtitle, Modifier.weight(1f))
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.Touch)
            .toggleable(value = checked, onValueChange = onChange, role = Role.Switch)
            .padding(horizontal = Dimens.Gutter, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Gap),
    ) {
        TitleSubtitle(title, subtitle, Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            ),
        )
    }
}

@Composable
private fun TitleSubtitle(title: String, subtitle: String?, modifier: Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
