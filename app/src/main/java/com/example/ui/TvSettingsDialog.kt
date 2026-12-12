package com.example.ui

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.preferences.CleanTubeSettings
import com.example.data.preferences.QualityCap
import com.example.data.preferences.VideoAspectRatio

@Composable
fun TvSettingsDialog(
    settings: CleanTubeSettings,
    onSelectQuality: (QualityCap) -> Unit,
    onSelectAspectRatio: (VideoAspectRatio) -> Unit,
    onToggleRememberAspectRatio: (Boolean) -> Unit,
    onToggleEndScreenCards: (Boolean) -> Unit,
    onToggleAdBlock: (Boolean) -> Unit,
    onToggleSafeDecoder: (Boolean) -> Unit,
    onOpenDeviceSignIn: () -> Unit,
    onReturnToTv: () -> Unit,
    onResetSignIn: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .padding(20.dp)
                .onPreviewKeyEvent { keyEvent ->
                    val code = keyEvent.nativeKeyEvent.keyCode
                    if (keyEvent.type == KeyEventType.KeyUp &&
                        (code == KeyEvent.KEYCODE_MENU ||
                            code == KeyEvent.KEYCODE_INFO ||
                            code == KeyEvent.KEYCODE_SETTINGS)
                    ) {
                        onDismiss()
                        true
                    } else {
                        false
                    }
                }
                .testTag("tv_settings_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = stringResource(R.string.settings_remote_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("close_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_close)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                Text(
                    text = stringResource(R.string.setting_quality_cap),
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QualityCap.entries.forEach { cap ->
                        FilterChip(
                            selected = settings.qualityCap == cap,
                            onClick = { onSelectQuality(cap) },
                            label = { Text(qualityLabel(cap), maxLines = 1) },
                            modifier = Modifier.testTag("settings_quality_${cap.name}")
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.label_aspect_ratio),
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VideoAspectRatio.entries.forEach { ratio ->
                        FilterChip(
                            selected = settings.aspectRatio == ratio,
                            onClick = { onSelectAspectRatio(ratio) },
                            label = { Text(ratio.label, maxLines = 1) },
                            modifier = Modifier.testTag("settings_aspect_${ratio.name}")
                        )
                    }
                }

                TvSettingSwitchRow(
                    title = stringResource(R.string.setting_remember_aspect_ratio),
                    subtitle = stringResource(R.string.setting_remember_aspect_ratio_desc),
                    checked = settings.rememberAspectRatio,
                    onCheckedChange = onToggleRememberAspectRatio,
                    testTag = "toggle_remember_aspect_ratio"
                )

                TvSettingSwitchRow(
                    title = stringResource(R.string.setting_end_screen_cards),
                    subtitle = stringResource(R.string.setting_end_screen_cards_desc),
                    checked = settings.showEndScreenCards,
                    onCheckedChange = onToggleEndScreenCards,
                    testTag = "toggle_end_screen_cards"
                )

                TvSettingSwitchRow(
                    title = stringResource(R.string.setting_ad_block),
                    subtitle = stringResource(R.string.setting_ad_block_desc),
                    checked = settings.adBlockEnabled,
                    onCheckedChange = onToggleAdBlock,
                    testTag = "toggle_ad_block"
                )

                TvSettingSwitchRow(
                    title = stringResource(R.string.setting_safe_decoder),
                    subtitle = stringResource(R.string.setting_safe_decoder_desc),
                    checked = settings.safeVideoDecoder,
                    onCheckedChange = onToggleSafeDecoder,
                    testTag = "toggle_safe_decoder"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                Text(
                    text = stringResource(R.string.section_google_signin),
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenDeviceSignIn,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("signin_device_button")
                    ) {
                        Text(stringResource(R.string.action_open_device_signin), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onReturnToTv,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("return_tv_button")
                    ) {
                        Text(stringResource(R.string.action_return_tv), maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = onResetSignIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("reset_auth_button")
                ) {
                    Text(stringResource(R.string.action_switch_account))
                }
            }
        }
    }
}

@Composable
private fun qualityLabel(cap: QualityCap): String = when (cap) {
    QualityCap.AUTO -> stringResource(R.string.quality_auto)
    QualityCap.HD_1080P -> stringResource(R.string.quality_1080p)
    QualityCap.HD_720P -> stringResource(R.string.quality_720p)
    QualityCap.SD_480P -> stringResource(R.string.quality_480p)
    QualityCap.SD_360P -> stringResource(R.string.quality_360p)
}

@Composable
private fun TvSettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(vertical = 6.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null
        )
    }
}
