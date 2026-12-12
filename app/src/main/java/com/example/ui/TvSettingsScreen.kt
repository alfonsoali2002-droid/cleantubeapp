package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.TvAspectRatio
import com.example.data.preferences.TvQualityCap
import com.example.data.preferences.YourTubeTvSettings
import com.example.ui.theme.YourTubeTheme
import com.example.ui.theme.YtTvCardSurface
import com.example.ui.theme.YtTvChipSurface
import com.example.ui.theme.YtTvElevated
import com.example.ui.theme.YtTvFocusWhite
import com.example.ui.theme.YtTvRed
import com.example.ui.theme.YtTvTextPrimary
import com.example.ui.theme.YtTvTextSecondary

@Composable
fun TvSettingsScreen(
    settings: YourTubeTvSettings,
    onSelectQuality: (TvQualityCap) -> Unit,
    onSelectAspectRatio: (TvAspectRatio) -> Unit,
    onToggleRememberAspectRatio: (Boolean) -> Unit,
    onToggleEndScreenCards: (Boolean) -> Unit,
    onToggleAdFilter: (Boolean) -> Unit,
    onToggleSafeDecoder: (Boolean) -> Unit,
    onOpenDeviceSignIn: () -> Unit,
    onReturnToTv: () -> Unit,
    onResetSignIn: () -> Unit,
    onDismiss: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { firstFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .safeDrawingPadding()
            .padding(24.dp)
            .testTag("tv_settings_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = YtTvElevated,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, YtTvChipSurface),
            modifier = Modifier
                .widthIn(max = 740.dp)
                .fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = YtTvTextPrimary
                        )
                        Text(
                            text = stringResource(R.string.settings_remote_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = YtTvTextSecondary
                        )
                    }
                    SettingsPillButton(
                        label = stringResource(R.string.cd_close),
                        isPrimary = false,
                        onClick = onDismiss,
                        modifier = Modifier.focusRequester(firstFocus),
                        testTag = "settings_close_button"
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    item {
                        SettingsSwitchItem(
                            title = stringResource(R.string.setting_ad_block),
                            description = stringResource(R.string.setting_ad_block_desc),
                            checked = settings.adFilterEnabled,
                            onToggle = { onToggleAdFilter(!settings.adFilterEnabled) },
                            testTag = "setting_ad_filter_switch"
                        )
                    }

                    item {
                        SettingsChoiceCard(
                            title = stringResource(R.string.setting_quality_cap),
                            options = TvQualityCap.entries.map { it.label to (it == settings.qualityCap) },
                            onSelect = { idx -> onSelectQuality(TvQualityCap.entries[idx]) }
                        )
                    }

                    item {
                        SettingsChoiceCard(
                            title = stringResource(R.string.label_aspect_ratio),
                            options = TvAspectRatio.entries.map { it.label to (it == settings.aspectRatio) },
                            onSelect = { idx -> onSelectAspectRatio(TvAspectRatio.entries[idx]) }
                        )
                    }

                    item {
                        SettingsSwitchItem(
                            title = stringResource(R.string.setting_remember_aspect_ratio),
                            description = stringResource(R.string.setting_remember_aspect_ratio_desc),
                            checked = settings.rememberAspectRatio,
                            onToggle = { onToggleRememberAspectRatio(!settings.rememberAspectRatio) }
                        )
                    }

                    item {
                        SettingsSwitchItem(
                            title = stringResource(R.string.setting_end_screen_cards),
                            description = stringResource(R.string.setting_end_screen_cards_desc),
                            checked = settings.showEndScreenCards,
                            onToggle = { onToggleEndScreenCards(!settings.showEndScreenCards) }
                        )
                    }

                    item {
                        SettingsSwitchItem(
                            title = stringResource(R.string.setting_safe_decoder),
                            description = stringResource(R.string.setting_safe_decoder_desc),
                            checked = settings.safeHardwareDecoder,
                            onToggle = { onToggleSafeDecoder(!settings.safeHardwareDecoder) }
                        )
                    }

                    item {
                        Surface(
                            color = YtTvCardSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = stringResource(R.string.section_google_signin),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = YtTvTextPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.section_google_signin_note),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = YtTvTextSecondary
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SettingsPillButton(
                                        label = stringResource(R.string.action_open_device_signin),
                                        isPrimary = true,
                                        onClick = onOpenDeviceSignIn
                                    )
                                    SettingsPillButton(
                                        label = stringResource(R.string.action_return_tv),
                                        isPrimary = false,
                                        onClick = onReturnToTv
                                    )
                                    SettingsPillButton(
                                        label = stringResource(R.string.action_switch_account),
                                        isPrimary = false,
                                        onClick = onResetSignIn
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchItem(
    title: String,
    description: String,
    checked: Boolean,
    onToggle: () -> Unit,
    testTag: String? = null
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        color = if (focused) YtTvChipSurface else YtTvCardSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (focused) 2.5.dp else 1.dp, if (focused) YtTvFocusWhite else Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onToggle)
            .let { m -> if (testTag != null) m.testTag(testTag) else m }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = YtTvTextPrimary)
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = description, style = MaterialTheme.typography.bodyMedium, color = YtTvTextSecondary)
            }
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = YtTvRed,
                    uncheckedThumbColor = YtTvTextSecondary,
                    uncheckedTrackColor = YtTvElevated
                )
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsChoiceCard(
    title: String,
    options: List<Pair<String, Boolean>>,
    onSelect: (Int) -> Unit
) {
    Surface(
        color = YtTvCardSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = YtTvTextPrimary)
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEachIndexed { idx, (label, selected) ->
                    SettingsPillButton(
                        label = label,
                        isPrimary = selected,
                        onClick = { onSelect(idx) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsPillButton(
    label: String,
    isPrimary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        color = when {
            focused -> YtTvFocusWhite
            isPrimary -> YtTvRed
            else -> YtTvChipSurface
        },
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .let { m -> if (testTag != null) m.testTag(testTag) else m }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (focused) Color.Black else Color.White,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
        )
    }
}

@Preview(device = "spec:width=1280dp,height=720dp,dpi=213")
@Composable
private fun TvSettingsScreenPreview() {
    YourTubeTheme {
        TvSettingsScreen(
            settings = YourTubeTvSettings(),
            onSelectQuality = {},
            onSelectAspectRatio = {},
            onToggleRememberAspectRatio = {},
            onToggleEndScreenCards = {},
            onToggleAdFilter = {},
            onToggleSafeDecoder = {},
            onOpenDeviceSignIn = {},
            onReturnToTv = {},
            onResetSignIn = {},
            onDismiss = {}
        )
    }
}
