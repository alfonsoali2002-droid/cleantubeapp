package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.CleanTubeUiState
import com.example.ui.ControlSheet
import kotlinx.coroutines.delay

@Composable
fun CleanTubeHud(
    uiState: CleanTubeUiState,
    onOpenSheet: (ControlSheet) -> Unit,
    onVoiceSearch: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onToggleHudPinned: () -> Unit,
    onSetHudPinned: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isActivelyPlaying = uiState.nowPlaying.videoId.isNotBlank() && uiState.nowPlaying.isPlaying

    // Automatically fade out the floating HUD bar during video playback
    LaunchedEffect(isActivelyPlaying, uiState.hudPinned, uiState.activeSheet) {
        if (isActivelyPlaying && uiState.hudPinned && uiState.activeSheet == ControlSheet.NONE) {
            delay(2500)
            onSetHudPinned(false)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        val isCompactWidth = maxWidth < 520.dp

        AnimatedVisibility(
            visible = uiState.hudPinned,
            enter = fadeIn(animationSpec = tween(150)),
            exit = fadeOut(animationSpec = tween(150)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isCompactWidth) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            AnimatedVisibility(
                                visible = !isActivelyPlaying,
                                enter = fadeIn(animationSpec = tween(150)),
                                exit = fadeOut(animationSpec = tween(150)),
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                BrandShieldChip(
                                    uiState = uiState,
                                    onClick = { onOpenSheet(ControlSheet.ENGINE_SETTINGS) }
                                )
                            }
                            if (isActivelyPlaying) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                            CollapseHudButton(onToggleHudPinned = onToggleHudPinned)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            HudActionButtons(
                                uiState = uiState,
                                onOpenSheet = onOpenSheet,
                                onVoiceSearch = onVoiceSearch,
                                onCycleAspectRatio = onCycleAspectRatio
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AnimatedVisibility(
                            visible = !isActivelyPlaying,
                            enter = fadeIn(animationSpec = tween(150)),
                            exit = fadeOut(animationSpec = tween(150)),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            BrandShieldChip(
                                uiState = uiState,
                                onClick = { onOpenSheet(ControlSheet.ENGINE_SETTINGS) }
                            )
                        }
                        if (isActivelyPlaying) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            HudActionButtons(
                                uiState = uiState,
                                onOpenSheet = onOpenSheet,
                                onVoiceSearch = onVoiceSearch,
                                onCycleAspectRatio = onCycleAspectRatio
                            )
                            CollapseHudButton(onToggleHudPinned = onToggleHudPinned)
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !uiState.hudPinned,
            enter = fadeIn(animationSpec = tween(150)),
            exit = fadeOut(animationSpec = tween(150)),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .alpha(if (isActivelyPlaying) 0.55f else 1f)
                    .testTag("hud_expand_pill")
            ) {
                IconButton(onClick = onToggleHudPinned) {
                    Icon(
                        imageVector = Icons.Filled.FullscreenExit,
                        contentDescription = stringResource(R.string.cd_open_controls),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun BrandShieldChip(
    uiState: CleanTubeUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag("hud_shield_badge")
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(
                    if (uiState.settings.adBlockEnabled) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = stringResource(R.string.ad_shield_active),
                tint = if (uiState.settings.adBlockEnabled) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "CleanTube",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (uiState.settings.adBlockEnabled) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = "${uiState.settings.adsBlockedTotal} blocked",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun HudActionButtons(
    uiState: CleanTubeUiState,
    onOpenSheet: (ControlSheet) -> Unit,
    onVoiceSearch: () -> Unit,
    onCycleAspectRatio: () -> Unit
) {
    IconButton(
        onClick = { onOpenSheet(ControlSheet.SEARCH_AND_CONTROLS) },
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("hud_search_button")
    ) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = stringResource(R.string.cd_search),
            tint = MaterialTheme.colorScheme.onSurface
        )
    }

    IconButton(
        onClick = onVoiceSearch,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("hud_voice_button")
    ) {
        Icon(
            imageVector = Icons.Filled.Mic,
            contentDescription = stringResource(R.string.cd_voice_search),
            tint = MaterialTheme.colorScheme.primary
        )
    }

    IconButton(
        onClick = onCycleAspectRatio,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("hud_aspect_ratio_button")
    ) {
        Icon(
            imageVector = Icons.Filled.AspectRatio,
            contentDescription = stringResource(R.string.cd_aspect_ratio),
            tint = MaterialTheme.colorScheme.onSurface
        )
    }

    IconButton(
        onClick = { onOpenSheet(ControlSheet.HISTORY_AND_QUEUE) },
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("hud_history_button")
    ) {
        Icon(
            imageVector = Icons.Filled.History,
            contentDescription = stringResource(R.string.tab_history),
            tint = MaterialTheme.colorScheme.onSurface
        )
    }

    IconButton(
        onClick = { onOpenSheet(ControlSheet.PHONE_REMOTE) },
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("hud_remote_button")
    ) {
        Icon(
            imageVector = Icons.Filled.Cast,
            contentDescription = stringResource(R.string.tab_remote),
            tint = if (uiState.remoteServer.isRunning) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }

    IconButton(
        onClick = { onOpenSheet(ControlSheet.ENGINE_SETTINGS) },
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("hud_settings_button")
    ) {
        Icon(
            imageVector = Icons.Filled.Tune,
            contentDescription = stringResource(R.string.tab_settings),
            tint = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CollapseHudButton(onToggleHudPinned: () -> Unit) {
    IconButton(
        onClick = onToggleHudPinned,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("hud_collapse_button")
    ) {
        Icon(
            imageVector = Icons.Filled.Fullscreen,
            contentDescription = stringResource(R.string.cd_fullscreen_toggle),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
