package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AspectRatioMode
import com.example.data.model.GoogleAccountSummary
import com.example.data.model.SponsorCategory
import com.example.data.model.VideoQualityCap
import com.example.data.network.YourTubeConfig
import com.example.data.preferences.UiScaleMode
import com.example.data.preferences.YourTubeSettings
import com.example.ui.DeviceSignInState
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvChipButton
import com.example.ui.components.YourTubeBrandHeader
import com.example.ui.theme.LocalTvMetrics
import com.example.ui.theme.YtTvCardSurface
import com.example.ui.theme.YtTvChipSurface
import com.example.ui.theme.YtTvElevated
import com.example.ui.theme.YtTvFocusWhite
import com.example.ui.theme.YtTvInfoBlue
import com.example.ui.theme.YtTvRed
import com.example.ui.theme.YtTvSponsorGreen
import com.example.ui.theme.YtTvTextMuted
import com.example.ui.theme.YtTvTextPrimary
import com.example.ui.theme.YtTvTextSecondary

private enum class SettingsTab(val label: String, val icon: ImageVector) {
    PLAYBACK("Playback & ExoPlayer", Icons.Filled.PlayCircle),
    SPONSORBLOCK("SponsorBlock & Ads", Icons.Filled.Shield),
    PERFORMANCE("Performance & TV", Icons.Filled.Memory),
    ACCOUNTS("Account & API", Icons.Filled.AccountCircle)
}

@Composable
fun SettingsScreen(
    settings: YourTubeSettings,
    activeAccount: GoogleAccountSummary?,
    onSelectQuality: (VideoQualityCap) -> Unit,
    onSelectAspectRatio: (AspectRatioMode) -> Unit,
    onToggleRememberAspect: (Boolean) -> Unit,
    onToggleResumePlayback: (Boolean) -> Unit,
    onToggleSafeDecoder: (Boolean) -> Unit,
    onToggleSponsorBlock: (Boolean) -> Unit,
    onCycleSponsorCategory: (SponsorCategory) -> Unit,
    onToggleYouTubePremium: (Boolean) -> Unit,
    onToggleLowRamMode: (Boolean) -> Unit,
    onSelectUiScale: (UiScaleMode) -> Unit,
    onOpenAccountSwitcher: () -> Unit
) {
    val metrics = LocalTvMetrics.current
    var activeTab by remember { mutableStateOf(SettingsTab.PLAYBACK) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = metrics.horizontalPadding, vertical = 20.dp)
            .testTag("settings_screen")
    ) {
        YourTubeBrandHeader(
            title = stringResource(R.string.settings_title),
            subtitle = stringResource(R.string.settings_remote_hint)
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Left Settings Categories Rail
            Column(
                modifier = Modifier.width(240.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsTab.entries.forEach { tab ->
                    var focused by remember { mutableStateOf(false) }
                    val selected = activeTab == tab
                    Surface(
                        color = when {
                            focused -> YtTvFocusWhite
                            selected -> YtTvCardSurface
                            else -> Color.Transparent
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focused = it.isFocused }
                            .focusable()
                            .clickable { activeTab = tab }
                            .testTag("settings_tab_${tab.name}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = when {
                                    focused -> Color.Black
                                    selected -> YtTvRed
                                    else -> YtTvTextSecondary
                                },
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (focused) Color.Black else YtTvTextPrimary
                            )
                        }
                    }
                }
            }

            // Right Settings Content
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeTab) {
                    SettingsTab.PLAYBACK -> {
                        item {
                            SettingsChoiceGroup(
                                title = "Max ExoPlayer Quality Cap",
                                description = "Limits maximum resolution to keep older Android 6.0 boxes smooth",
                                options = VideoQualityCap.entries.map { it.label to (it == settings.maxQualityCap) },
                                onSelect = { index -> onSelectQuality(VideoQualityCap.entries[index]) }
                            )
                        }
                        item {
                            SettingsChoiceGroup(
                                title = "Default Aspect Ratio",
                                description = "Aspect ratio mode applied in ExoPlayer 2.18.7",
                                options = AspectRatioMode.entries.map { it.label to (it == settings.aspectRatio) },
                                onSelect = { index -> onSelectAspectRatio(AspectRatioMode.entries[index]) }
                            )
                        }
                        item {
                            SettingsToggleRow(
                                title = "Keep Aspect Ratio Across Videos",
                                description = "Preserves your aspect ratio choice when switching videos",
                                checked = settings.rememberAspectRatio,
                                onToggle = { onToggleRememberAspect(!settings.rememberAspectRatio) }
                            )
                        }
                        item {
                            SettingsToggleRow(
                                title = "Resume Playback Position",
                                description = "Saves local watch timestamps in Room database",
                                checked = settings.resumePlaybackEnabled,
                                onToggle = { onToggleResumePlayback(!settings.resumePlaybackEnabled) }
                            )
                        }
                        item {
                            SettingsToggleRow(
                                title = "Safe Android 6.0 Hardware Decoder Fallback",
                                description = "Enables ExoPlayer MediaCodec fallback for legacy Amlogic/Rockchip TV boxes",
                                checked = settings.safeHardwareDecoder,
                                onToggle = { onToggleSafeDecoder(!settings.safeHardwareDecoder) }
                            )
                        }
                    }

                    SettingsTab.SPONSORBLOCK -> {
                        item {
                            SettingsToggleRow(
                                title = "Enable SponsorBlock",
                                description = "Uses community-submitted SponsorBlock timestamps (sponsor.ajay.app)",
                                checked = settings.sponsorBlockEnabled,
                                onToggle = { onToggleSponsorBlock(!settings.sponsorBlockEnabled) }
                            )
                        }
                        item {
                            SettingsToggleRow(
                                title = "YouTube Premium Account Mode",
                                description = "Marks your signed-in account as YouTube Premium (official ad-free via YouTube)",
                                checked = settings.isYouTubePremiumDeclared,
                                onToggle = { onToggleYouTubePremium(!settings.isYouTubePremiumDeclared) }
                            )
                        }
                        item {
                            Surface(
                                color = YtTvElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, YtTvInfoBlue.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Advertising & API Policy Notice: YourTube does not inject ads or bypass YouTube access/ad controls. Official YouTube ads are controlled solely by your YouTube Premium membership in Google/YouTube systems; SponsorBlock skips creator-embedded sponsor/intro/outro segments using community timestamps.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = YtTvTextSecondary,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                        items(SponsorCategory.entries, key = { it.apiKey }) { category ->
                            val statusText = when {
                                category in settings.autoSkipCategories -> "Auto-Skip"
                                category in settings.manualSkipCategories -> "Manual Skip Button"
                                else -> "Disabled"
                            }
                            SettingsActionRow(
                                title = category.displayName,
                                description = "Press OK to cycle behavior (Auto-Skip → Manual Skip → Disabled)",
                                badgeText = statusText,
                                badgeColor = when (statusText) {
                                    "Auto-Skip" -> YtTvSponsorGreen
                                    "Manual Skip Button" -> YtTvInfoBlue
                                    else -> YtTvTextMuted
                                },
                                onClick = { onCycleSponsorCategory(category) }
                            )
                        }
                    }

                    SettingsTab.PERFORMANCE -> {
                        item {
                            SettingsToggleRow(
                                title = "Low-RAM Optimization (512 MB – 1 GB)",
                                description = "Uses RGB_565 thumbnails, 16 MB ExoPlayer buffer cap, and zero transition animations",
                                checked = settings.lowRamMode,
                                onToggle = { onToggleLowRamMode(!settings.lowRamMode) }
                            )
                        }
                        item {
                            SettingsChoiceGroup(
                                title = "TV UI Resolution Scaling",
                                description = "Adjust card grid & spacing for 720p, 1080p, or 4K TV displays",
                                options = UiScaleMode.entries.map { it.label to (it == settings.uiScaleMode) },
                                onSelect = { index -> onSelectUiScale(UiScaleMode.entries[index]) }
                            )
                        }
                    }

                    SettingsTab.ACCOUNTS -> {
                        item {
                            SettingsActionRow(
                                title = activeAccount?.let { "Signed in: ${it.email}" } ?: "Guest Mode (Not signed in)",
                                description = "Open Google Account Switcher & OAuth 2.0 Device Flow (google.com/device)",
                                badgeText = if (activeAccount != null) "Manage" else "Sign In",
                                badgeColor = YtTvRed,
                                onClick = onOpenAccountSwitcher
                            )
                        }
                        item {
                            SettingsActionRow(
                                title = "YouTube Data API v3 Status",
                                description = if (YourTubeConfig.isYouTubeApiConfigured) {
                                    "Configured via BuildConfig secret"
                                } else {
                                    "Not configured — add YOUTUBE_API_KEY in AI Studio Secrets"
                                },
                                badgeText = if (YourTubeConfig.isYouTubeApiConfigured) "Active" else "Not Set",
                                badgeColor = if (YourTubeConfig.isYouTubeApiConfigured) YtTvSponsorGreen else YtTvTextMuted,
                                onClick = {}
                            )
                        }
                        item {
                            SettingsActionRow(
                                title = "Google OAuth 2.0 Device Client",
                                description = if (YourTubeConfig.isOAuthConfigured) {
                                    "Configured via BuildConfig secret (passwordless TV Device Flow)"
                                } else {
                                    "Not configured — add GOOGLE_OAUTH_CLIENT_ID in AI Studio Secrets"
                                },
                                badgeText = if (YourTubeConfig.isOAuthConfigured) "Ready" else "Not Set",
                                badgeColor = if (YourTubeConfig.isOAuthConfigured) YtTvSponsorGreen else YtTvTextMuted,
                                onClick = onOpenAccountSwitcher
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        color = if (focused) YtTvElevated else YtTvCardSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (focused) 2.5.dp else 1.dp, if (focused) YtTvFocusWhite else Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = YtTvTextPrimary)
                Spacer(modifier = Modifier.height(3.dp))
                Text(text = description, style = MaterialTheme.typography.bodyMedium, color = YtTvTextSecondary)
            }
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = YtTvRed,
                    uncheckedThumbColor = YtTvTextSecondary,
                    uncheckedTrackColor = YtTvChipSurface
                )
            )
        }
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    description: String,
    badgeText: String,
    badgeColor: Color,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        color = if (focused) YtTvElevated else YtTvCardSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (focused) 2.5.dp else 1.dp, if (focused) YtTvFocusWhite else Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = YtTvTextPrimary)
                Spacer(modifier = Modifier.height(3.dp))
                Text(text = description, style = MaterialTheme.typography.bodyMedium, color = YtTvTextSecondary)
            }
            Surface(
                color = badgeColor.copy(alpha = 0.18f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelLarge,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsChoiceGroup(
    title: String,
    description: String,
    options: List<Pair<String, Boolean>>,
    onSelect: (Int) -> Unit
) {
    Surface(
        color = YtTvCardSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = YtTvTextPrimary)
            Spacer(modifier = Modifier.height(3.dp))
            Text(text = description, style = MaterialTheme.typography.bodyMedium, color = YtTvTextSecondary)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                options.forEachIndexed { idx, (label, selected) ->
                    TvChipButton(
                        label = label,
                        selected = selected,
                        onClick = { onSelect(idx) }
                    )
                }
            }
        }
    }
}

@Composable
fun AccountSwitcherDialog(
    accounts: List<GoogleAccountSummary>,
    deviceSignInState: DeviceSignInState,
    onStartDeviceSignIn: () -> Unit,
    onCancelDeviceSignIn: () -> Unit,
    onSwitchAccount: (String) -> Unit,
    onSwitchToGuest: () -> Unit,
    onRefreshActiveToken: () -> Unit,
    onSignOutAccount: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = YtTvElevated,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, YtTvChipSurface),
            modifier = Modifier
                .width(680.dp)
                .padding(24.dp)
                .testTag("account_switcher_dialog")
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Google Accounts & TV Sign-In",
                        style = MaterialTheme.typography.headlineSmall,
                        color = YtTvTextPrimary
                    )
                    TvActionButton(
                        label = "Close",
                        icon = Icons.Filled.Close,
                        onClick = onDismiss
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (deviceSignInState.isActive) {
                    Surface(
                        color = YtTvCardSurface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.device_auth_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = YtTvTextPrimary
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            when {
                                deviceSignInState.isLoadingCode -> {
                                    CircularProgressIndicator(color = YtTvRed)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = deviceSignInState.statusMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = YtTvTextSecondary
                                    )
                                }
                                deviceSignInState.errorMessage != null -> {
                                    Text(
                                        text = deviceSignInState.errorMessage,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = YtTvRed
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    TvActionButton(
                                        label = "Cancel",
                                        onClick = onCancelDeviceSignIn
                                    )
                                }
                                deviceSignInState.deviceCodeResponse != null -> {
                                    val code = deviceSignInState.deviceCodeResponse
                                    Text(
                                        text = "${stringResource(R.string.device_auth_step_1)}  ${code.verificationUrl}",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = YtTvInfoBlue
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.device_auth_step_2),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = YtTvTextSecondary
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Surface(
                                        color = Color.Black,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = code.userCode,
                                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                                            color = YtTvFocusWhite,
                                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            color = YtTvRed,
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Text(
                                            text = stringResource(R.string.device_auth_waiting),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = YtTvTextSecondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))
                                    TvActionButton(
                                        label = "Cancel Sign-In",
                                        onClick = onCancelDeviceSignIn
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Never enter your Google password on TV. Authorize safely via google.com/device on your phone or PC.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = YtTvTextSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    LazyColumn(
                        modifier = Modifier.height(220.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(accounts, key = { it.accountId }) { acc ->
                            Surface(
                                color = YtTvCardSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = if (acc.isActive) BorderStroke(1.5.dp, YtTvSponsorGreen) else null,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (acc.avatarUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = acc.avatarUrl,
                                                contentDescription = acc.displayName,
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.AccountCircle,
                                                contentDescription = null,
                                                tint = YtTvTextSecondary,
                                                modifier = Modifier.size(40.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = acc.displayName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = YtTvTextPrimary
                                                )
                                                if (acc.isActive) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Icon(
                                                        imageVector = Icons.Filled.CheckCircle,
                                                        contentDescription = "Active",
                                                        tint = YtTvSponsorGreen,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = acc.email,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = YtTvTextSecondary
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (!acc.isActive) {
                                            TvActionButton(
                                                label = "Use",
                                                onClick = { onSwitchAccount(acc.accountId) }
                                            )
                                        } else {
                                            TvActionButton(
                                                label = "Renew",
                                                icon = Icons.Filled.Refresh,
                                                onClick = onRefreshActiveToken
                                            )
                                        }
                                        TvActionButton(
                                            label = "Logout",
                                            icon = Icons.Filled.Logout,
                                            onClick = { onSignOutAccount(acc.accountId) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvActionButton(
                            label = "Add Account (google.com/device)",
                            icon = Icons.Filled.Add,
                            isPrimary = true,
                            onClick = onStartDeviceSignIn,
                            testTag = "account_device_signin_button"
                        )
                        TvActionButton(
                            label = "Use Guest Mode",
                            onClick = onSwitchToGuest
                        )
                    }
                }
            }
        }
    }
}
