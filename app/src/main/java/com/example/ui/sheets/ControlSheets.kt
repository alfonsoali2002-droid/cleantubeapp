package com.example.ui.sheets

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddToQueue
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.QueueItemEntity
import com.example.data.local.WatchHistoryEntity
import com.example.data.preferences.CleanTubeSettings
import com.example.data.preferences.InterfaceMode
import com.example.data.preferences.QualityCap
import com.example.data.preferences.SidebarMenuItem
import com.example.data.preferences.VideoAspectRatio
import com.example.engine.CleanTubeScripts
import com.example.ui.CleanTubeUiState
import com.example.ui.ControlSheet
import com.example.ui.PlayerViewModel
import kotlin.math.roundToInt

@Composable
fun CleanTubeOverlayContainer(
    uiState: CleanTubeUiState,
    viewModel: PlayerViewModel,
    onVoiceSearch: () -> Unit,
    onRunJs: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    if (uiState.activeSheet == ControlSheet.NONE) return

    BackHandler { viewModel.closeSheet() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.85f))
            .clickable(onClick = { viewModel.closeSheet() })
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .navigationBarsPadding()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SheetHeader(
                    activeSheet = uiState.activeSheet,
                    onSelectSheet = { viewModel.openSheet(it) },
                    onClose = { viewModel.closeSheet() }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                when (uiState.activeSheet) {
                    ControlSheet.SEARCH_AND_CONTROLS -> SearchAndControlsContent(
                        uiState = uiState,
                        viewModel = viewModel,
                        onVoiceSearch = onVoiceSearch,
                        onRunJs = onRunJs
                    )
                    ControlSheet.HISTORY_AND_QUEUE -> HistoryAndQueueContent(
                        uiState = uiState,
                        viewModel = viewModel
                    )
                    ControlSheet.PHONE_REMOTE -> PhoneRemoteContent(
                        uiState = uiState,
                        viewModel = viewModel,
                        onNotify = onNotify
                    )
                    ControlSheet.ENGINE_SETTINGS -> EngineSettingsContent(
                        uiState = uiState,
                        viewModel = viewModel
                    )
                    ControlSheet.NONE -> Unit
                }
            }
        }
    }
}

@Composable
private fun SheetHeader(
    activeSheet: ControlSheet,
    onSelectSheet: (ControlSheet) -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SheetTabChip(
                label = stringResource(R.string.tab_player),
                selected = activeSheet == ControlSheet.SEARCH_AND_CONTROLS,
                onClick = { onSelectSheet(ControlSheet.SEARCH_AND_CONTROLS) },
                testTag = "tab_controls"
            )
            SheetTabChip(
                label = stringResource(R.string.tab_history),
                selected = activeSheet == ControlSheet.HISTORY_AND_QUEUE,
                onClick = { onSelectSheet(ControlSheet.HISTORY_AND_QUEUE) },
                testTag = "tab_history"
            )
            SheetTabChip(
                label = stringResource(R.string.tab_remote),
                selected = activeSheet == ControlSheet.PHONE_REMOTE,
                onClick = { onSelectSheet(ControlSheet.PHONE_REMOTE) },
                testTag = "tab_remote"
            )
            SheetTabChip(
                label = stringResource(R.string.tab_settings),
                selected = activeSheet == ControlSheet.ENGINE_SETTINGS,
                onClick = { onSelectSheet(ControlSheet.ENGINE_SETTINGS) },
                testTag = "tab_engine"
            )
        }
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("close_sheet_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.cd_close)
            )
        }
    }
}

@Composable
private fun SheetTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun SearchAndControlsContent(
    uiState: CleanTubeUiState,
    viewModel: PlayerViewModel,
    onVoiceSearch: () -> Unit,
    onRunJs: (String) -> Unit
) {
    val visibleSidebarItems = SidebarMenuItem.entries.filter {
        uiState.settings.isSidebarItemVisible(it)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = { viewModel.updateSearchQuery(it) },
            placeholder = { Text(stringResource(R.string.search_placeholder)) },
            singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                IconButton(
                    onClick = onVoiceSearch,
                    modifier = Modifier.testTag("sheet_voice_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = stringResource(R.string.cd_voice_search),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = { viewModel.submitSearchOrUrl(uiState.searchQuery) }
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { viewModel.submitSearchOrUrl(uiState.searchQuery) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("search_play_button")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Search / Play")
            }
            OutlinedButton(
                onClick = { viewModel.submitSearchOrUrl(uiState.searchQuery, enqueueInsteadOfPlay = true) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("enqueue_button")
            ) {
                Icon(Icons.Filled.AddToQueue, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("+ Queue")
            }
        }

        // Now Playing title & transport with transparent title backdrop (no dark/black box behind video titles)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = uiState.nowPlaying.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${uiState.nowPlaying.channel} • ${formatTime(uiState.nowPlaying.positionSeconds)} / ${formatTime(uiState.nowPlaying.durationSeconds)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { viewModel.goHomeUrl() },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.Home, contentDescription = "YouTube TV Home")
                }
                IconButton(
                    onClick = { viewModel.seekBy(-10) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.FastRewind, contentDescription = "Rewind 10 seconds")
                }
                Button(
                    onClick = { viewModel.togglePlayPause() },
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("transport_play_pause")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause)
                    )
                }
                IconButton(
                    onClick = { viewModel.seekBy(10) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.FastForward, contentDescription = "Forward 10 seconds")
                }
                IconButton(
                    onClick = { viewModel.playNextInQueue() },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_video)
                    )
                }
            }

            // Player Aspect Ratio button & 1080p-capped Quality selector
            OutlinedButton(
                onClick = { viewModel.cycleAspectRatio() },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("aspect_ratio_button")
            ) {
                Icon(Icons.Filled.AspectRatio, contentDescription = stringResource(R.string.cd_aspect_ratio))
                Spacer(Modifier.width(8.dp))
                Text("${stringResource(R.string.label_aspect_ratio)}: ${uiState.settings.aspectRatio.label}")
            }

            Text(
                text = stringResource(R.string.setting_quality_cap),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QualityCap.entries.forEach { cap ->
                    FilterChip(
                        selected = uiState.settings.qualityCap == cap,
                        onClick = { viewModel.setQualityCap(cap) },
                        label = { Text(qualityLabel(cap), maxLines = 1) },
                        modifier = Modifier.testTag("player_quality_${cap.name}")
                    )
                }
            }
        }

        if (visibleSidebarItems.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.setting_sidebar_menu),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    visibleSidebarItems.forEach { item ->
                        AssistChip(
                            onClick = { viewModel.navigateToSidebarItem(item) },
                            label = { Text(item.label, maxLines = 1) },
                            modifier = Modifier.testTag("quick_sidebar_${item.key}")
                        )
                    }
                }
            }
        }

        // Virtual TV D-Pad for touchscreens driving YouTube TV Leanback UI
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "TV LEANBACK D-PAD",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = { onRunJs(CleanTubeScripts.dispatchRemoteKeyScript(38, "ArrowUp")) },
                modifier = Modifier.size(width = 76.dp, height = 48.dp)
            ) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "D-Pad Up")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onRunJs(CleanTubeScripts.dispatchRemoteKeyScript(37, "ArrowLeft")) },
                    modifier = Modifier.size(width = 76.dp, height = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "D-Pad Left")
                }
                Button(
                    onClick = { onRunJs(CleanTubeScripts.dispatchRemoteKeyScript(13, "Enter")) },
                    modifier = Modifier.size(width = 76.dp, height = 48.dp)
                ) {
                    Text("OK")
                }
                OutlinedButton(
                    onClick = { onRunJs(CleanTubeScripts.dispatchRemoteKeyScript(39, "ArrowRight")) },
                    modifier = Modifier.size(width = 76.dp, height = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "D-Pad Right")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onRunJs(CleanTubeScripts.dispatchRemoteKeyScript(27, "Escape")) },
                    modifier = Modifier.size(width = 76.dp, height = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "TV Back")
                }
                OutlinedButton(
                    onClick = { onRunJs(CleanTubeScripts.dispatchRemoteKeyScript(40, "ArrowDown")) },
                    modifier = Modifier.size(width = 76.dp, height = 48.dp)
                ) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "D-Pad Down")
                }
                Spacer(modifier = Modifier.width(76.dp))
            }
        }
    }
}

@Composable
private fun HistoryAndQueueContent(
    uiState: CleanTubeUiState,
    viewModel: PlayerViewModel
) {
    val filteredHistory = uiState.filteredHistory

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 460.dp)
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (uiState.queue.isNotEmpty()) {
            item(contentType = "section_header") {
                Text(
                    text = "${stringResource(R.string.queue_title)} (${uiState.queue.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            items(
                items = uiState.queue,
                key = { "q_${it.id}" },
                contentType = { "queue_item" }
            ) { qItem ->
                QueueItemCard(
                    item = qItem,
                    onPlay = { viewModel.playVideoById(qItem.videoId, resumeFromHistory = false) },
                    onRemove = { viewModel.removeFromQueue(qItem.id) }
                )
            }
            item(contentType = "divider") {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            }
        }

        item(contentType = "history_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.history_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.history_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (uiState.history.isNotEmpty()) {
                    TextButton(
                        onClick = { viewModel.clearHistory() },
                        modifier = Modifier.testTag("clear_history_button")
                    ) {
                        Text(stringResource(R.string.clear_history))
                    }
                }
            }
        }

        if (uiState.history.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = uiState.historyFilter,
                    onValueChange = { viewModel.updateHistoryFilter(it) },
                    placeholder = { Text("Filter local watch history…") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (filteredHistory.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_history_empty_1796986075343),
                        contentDescription = stringResource(R.string.cd_history_empty),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                    Text(
                        text = stringResource(R.string.history_empty_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = stringResource(R.string.history_empty_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(
                items = filteredHistory,
                key = { it.videoId },
                contentType = { "history_item" }
            ) { entry ->
                HistoryItemCard(
                    item = entry,
                    onResume = { viewModel.playVideoById(entry.videoId, explicitResumeSeconds = entry.positionSeconds) },
                    onDelete = { viewModel.deleteHistoryItem(entry.videoId) }
                )
            }
        }
    }
}

@Composable
private fun QueueItemCard(
    item: QueueItemEntity,
    onPlay: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    // Transparent container so video titles never sit inside a dark/black box
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(item.thumbnailUrl)
                    .size(176, 104)
                    .crossfade(false)
                    .build(),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 88.dp, height = 52.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Queued via ${item.addedBy}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
            IconButton(onClick = onRemove, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = stringResource(R.string.cd_remove_item))
            }
        }
    }
}

@Composable
private fun HistoryItemCard(
    item: WatchHistoryEntity,
    onResume: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val progress = if (item.durationSeconds > 0) {
        (item.positionSeconds.toFloat() / item.durationSeconds.toFloat()).coerceIn(0f, 1f)
    } else 0f

    // Transparent container so video titles sit cleanly without a dark/black background bar
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onResume)
            .testTag("history_card_${item.videoId}")
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 104.dp, height = 60.dp)
                    .clip(RoundedCornerShape(10.dp))
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(item.thumbnailUrl)
                        .size(208, 120)
                        .crossfade(false)
                        .build(),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Icon(
                    imageVector = Icons.Filled.PlayCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                    modifier = Modifier
                        .size(26.dp)
                        .align(Alignment.Center)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.channelName} • Resume ${formatTime(item.positionSeconds)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                if (progress > 0f) {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = stringResource(R.string.cd_remove_item))
            }
        }
    }
}

@Composable
private fun PhoneRemoteContent(
    uiState: CleanTubeUiState,
    viewModel: PlayerViewModel,
    onNotify: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val remoteUrl = uiState.remoteServer.url
    val copiedMessage = stringResource(R.string.url_copied)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_remote_hero_1796986073558),
            contentDescription = stringResource(R.string.cd_remote_hero),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(155.dp)
                .clip(RoundedCornerShape(18.dp))
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.remote_title), style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(R.string.remote_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = uiState.settings.phoneRemoteEnabled,
                onCheckedChange = { viewModel.setPhoneRemoteEnabled(it) },
                colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier.testTag("remote_server_switch")
            )
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.remoteServer.isRunning) Icons.Filled.Wifi else Icons.Filled.Cast,
                        contentDescription = null,
                        tint = if (uiState.remoteServer.isRunning) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Text(
                        text = if (uiState.remoteServer.isRunning) {
                            stringResource(R.string.remote_server_on)
                        } else {
                            stringResource(R.string.remote_server_off)
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                if (uiState.remoteServer.isRunning && remoteUrl != null) {
                    Text(
                        text = stringResource(R.string.remote_open_browser),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = remoteUrl,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = MaterialTheme.typography.labelMedium.fontFamily
                            ),
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(remoteUrl))
                                onNotify(copiedMessage)
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy_url)
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.remote_no_wifi),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                uiState.remoteServer.lastCommand?.let { last ->
                    Text(
                        text = "Last command: $last",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }
    }
}

@Composable
private fun EngineSettingsContent(
    uiState: CleanTubeUiState,
    viewModel: PlayerViewModel
) {
    val s = uiState.settings
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Android 5+ compatibility banner & stats
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tv,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = stringResource(
                            R.string.webview_compat_note,
                            Build.VERSION.RELEASE ?: "5+",
                            Build.VERSION.SDK_INT
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Text(
                    text = "${s.adsBlockedTotal} ads • ${s.sponsorsSkippedTotal} skips",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        // Interface Mode Selector
        Text(stringResource(R.string.setting_interface_mode), style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InterfaceMode.entries.forEach { mode ->
                val selected = s.interfaceMode == mode
                Button(
                    onClick = { viewModel.setInterfaceMode(mode) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("mode_${mode.name}")
                ) {
                    Text(
                        text = if (mode == InterfaceMode.TV_LEANBACK) "YouTube TV" else "Mobile Web",
                        maxLines = 1
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

        Text(
            text = stringResource(R.string.section_playback_settings),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )

        // Video Quality Selector (Auto by default, capped at 1080p max — no 1440p/4K)
        Text(stringResource(R.string.setting_quality_cap), style = MaterialTheme.typography.titleMedium)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            QualityCap.entries.forEach { cap ->
                FilterChip(
                    selected = s.qualityCap == cap,
                    onClick = { viewModel.setQualityCap(cap) },
                    label = { Text(qualityLabel(cap)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_quality_${cap.name}")
                )
            }
        }

        SettingToggleRow(
            title = stringResource(R.string.setting_live_quality_lock),
            subtitle = stringResource(R.string.setting_live_quality_lock_desc),
            checked = s.lockLiveQuality,
            onCheckedChange = { viewModel.setLockLiveQuality(it) },
            testTag = "toggle_live_quality_lock"
        )

        // Consistent full-screen video sizing & Aspect Ratio preference
        Text(stringResource(R.string.label_aspect_ratio), style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VideoAspectRatio.entries.forEach { ratio ->
                FilterChip(
                    selected = s.aspectRatio == ratio,
                    onClick = { viewModel.setAspectRatio(ratio) },
                    label = { Text(ratio.label, maxLines = 1) },
                    modifier = Modifier.testTag("settings_aspect_${ratio.name}")
                )
            }
        }

        SettingToggleRow(
            title = stringResource(R.string.setting_remember_aspect_ratio),
            subtitle = stringResource(R.string.setting_remember_aspect_ratio_desc),
            checked = s.rememberAspectRatio,
            onCheckedChange = { viewModel.setRememberAspectRatio(it) },
            testTag = "toggle_remember_aspect_ratio"
        )

        SettingToggleRow(
            title = stringResource(R.string.setting_end_screen_cards),
            subtitle = stringResource(R.string.setting_end_screen_cards_desc),
            checked = s.showEndScreenCards,
            onCheckedChange = { viewModel.setShowEndScreenCards(it) },
            testTag = "toggle_end_screen_cards"
        )

        // Audio Sync / Delay slider (-500ms to +500ms in 25ms steps)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.setting_audio_sync),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.setting_audio_sync_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val sign = if (s.audioSyncOffsetMs > 0) "+" else ""
                    Text(
                        text = "$sign${s.audioSyncOffsetMs} ms",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.testTag("audio_sync_value")
                    )
                    if (s.audioSyncOffsetMs != 0) {
                        TextButton(
                            onClick = { viewModel.setAudioSyncOffsetMs(0) },
                            modifier = Modifier.testTag("audio_sync_reset")
                        ) {
                            Text("Reset")
                        }
                    }
                }
            }
            Slider(
                value = s.audioSyncOffsetMs.toFloat(),
                onValueChange = { raw ->
                    val snapped = ((raw / CleanTubeSettings.AUDIO_SYNC_STEP_MS).roundToInt() *
                        CleanTubeSettings.AUDIO_SYNC_STEP_MS)
                    viewModel.setAudioSyncOffsetMs(snapped)
                },
                valueRange = CleanTubeSettings.AUDIO_SYNC_MIN_MS.toFloat()..CleanTubeSettings.AUDIO_SYNC_MAX_MS.toFloat(),
                steps = 39,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("audio_sync_slider")
            )
        }

        SettingToggleRow(
            title = stringResource(R.string.setting_ad_block),
            subtitle = stringResource(R.string.setting_ad_block_desc),
            checked = s.adBlockEnabled,
            onCheckedChange = { viewModel.setAdBlockEnabled(it) },
            testTag = "toggle_ad_block"
        )
        SettingToggleRow(
            title = stringResource(R.string.setting_sponsor_block),
            subtitle = stringResource(R.string.setting_sponsor_block_desc),
            checked = s.sponsorBlockEnabled,
            onCheckedChange = { viewModel.setSponsorBlockEnabled(it) },
            testTag = "toggle_sponsor_block"
        )
        SettingToggleRow(
            title = stringResource(R.string.setting_force_sdr),
            subtitle = stringResource(R.string.setting_force_sdr_desc),
            checked = s.forceSdr,
            onCheckedChange = { viewModel.setForceSdr(it) },
            testTag = "toggle_force_sdr"
        )
        SettingToggleRow(
            title = stringResource(R.string.setting_refresh_rate),
            subtitle = stringResource(R.string.setting_refresh_rate_desc),
            checked = s.matchRefreshRate,
            onCheckedChange = { viewModel.setMatchRefreshRate(it) },
            testTag = "toggle_refresh_rate"
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

        // Sidebar Menu Customization section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sidebar_menu_section"),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.setting_sidebar_menu),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = stringResource(R.string.setting_sidebar_menu_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            SidebarMenuItem.entries.forEach { item ->
                val visible = s.isSidebarItemVisible(item)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { viewModel.setSidebarItemVisible(item, !visible) }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Switch(
                        checked = visible,
                        onCheckedChange = { viewModel.setSidebarItemVisible(item, it) },
                        modifier = Modifier.testTag("sidebar_toggle_${item.key}")
                    )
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
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

private fun formatTime(totalSeconds: Long): String {
    if (totalSeconds <= 0L) return "0:00"
    val hrs = totalSeconds / 3600
    val mins = (totalSeconds % 3600) / 60
    val secs = totalSeconds % 60
    return if (hrs > 0) {
        "%d:%02d:%02d".format(hrs, mins, secs)
    } else {
        "%d:%02d".format(mins, secs)
    }
}
