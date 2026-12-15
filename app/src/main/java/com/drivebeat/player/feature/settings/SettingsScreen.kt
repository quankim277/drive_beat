package com.drivebeat.player.feature.settings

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drivebeat.player.R
import com.drivebeat.player.core.locale.AppLocale
import com.drivebeat.player.domain.model.PlaybackMode
import com.drivebeat.player.ui.components.DbSlider
import com.drivebeat.player.ui.components.SectionCard
import com.drivebeat.player.ui.theme.Dimens
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, language: String, onLanguage: (String) -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.settings.collectAsStateWithLifecycle()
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
            SectionCard(stringResource(R.string.settings_overlay)) {
                SwitchRow(stringResource(R.string.settings_overlay_enable), null, state.overlayEnabled, viewModel::setOverlayEnabled)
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
