package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.ChannelItem
import com.example.data.model.VideoItem
import com.example.ui.components.TvActionButton
import com.example.ui.components.TvChannelCard
import com.example.ui.components.TvChipButton
import com.example.ui.components.TvVideoCard
import com.example.ui.components.YourTubeBrandHeader
import com.example.ui.theme.LocalTvMetrics
import com.example.ui.theme.YtTvCardSurface
import com.example.ui.theme.YtTvChipSurface
import com.example.ui.theme.YtTvFocusWhite
import com.example.ui.theme.YtTvRed
import com.example.ui.theme.YtTvTextMuted
import com.example.ui.theme.YtTvTextPrimary
import com.example.ui.theme.YtTvTextSecondary

private val TV_KEY_ROWS = listOf(
    listOf("A", "B", "C", "D", "E", "F", "G"),
    listOf("H", "I", "J", "K", "L", "M", "N"),
    listOf("O", "P", "Q", "R", "S", "T", "U"),
    listOf("V", "W", "X", "Y", "Z", "0", "1"),
    listOf("2", "3", "4", "5", "6", "7", "8"),
    listOf("9", "-", "'")
)

@Composable
fun SearchScreen(
    query: String,
    isSearching: Boolean,
    errorMessage: String?,
    searchHistory: List<String>,
    videoResults: List<VideoItem>,
    channelResults: List<ChannelItem>,
    onQueryChange: (String) -> Unit,
    onExecuteSearch: (String) -> Unit,
    onClearHistory: () -> Unit,
    onVoiceUnavailable: () -> Unit,
    onOpenVideo: (VideoItem, List<VideoItem>) -> Unit,
    onOpenChannel: (String) -> Unit
) {
    val metrics = LocalTvMetrics.current

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                onQueryChange(spoken)
                onExecuteSearch(spoken)
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = metrics.horizontalPadding, vertical = 20.dp)
            .testTag("search_screen"),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Left D-Pad TV Keyboard & Query Box (modeled on YouTube TV)
        Column(
            modifier = Modifier
                .width(340.dp)
                .fillMaxHeight()
        ) {
            Surface(
                color = YtTvCardSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = YtTvTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = query.ifBlank { "Type with remote or use Voice…" },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (query.isBlank()) YtTvTextMuted else YtTvTextPrimary,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Voice + Clear + Space + Backspace + Search controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TvKeyIconButton(
                    icon = Icons.Filled.Mic,
                    contentDescription = "Voice search",
                    onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to search YourTube")
                        }
                        runCatching { voiceLauncher.launch(intent) }
                            .onFailure { onVoiceUnavailable() }
                    },
                    modifier = Modifier.weight(1f)
                )
                TvKeyIconButton(
                    icon = Icons.Filled.SpaceBar,
                    contentDescription = "Space",
                    onClick = { onQueryChange("$query ") },
                    modifier = Modifier.weight(1f)
                )
                TvKeyIconButton(
                    icon = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = "Backspace",
                    onClick = {
                        if (query.isNotEmpty()) onQueryChange(query.dropLast(1))
                    },
                    modifier = Modifier.weight(1f)
                )
                TvKeyIconButton(
                    icon = Icons.Filled.Clear,
                    contentDescription = "Clear",
                    onClick = { onQueryChange("") },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 7-column TV D-pad keyboard grid
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TV_KEY_ROWS.forEach { rowKeys ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowKeys.forEach { keyLabel ->
                            TvKeyCharButton(
                                label = keyLabel,
                                onClick = { onQueryChange(query + keyLabel.lowercase()) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowKeys.size < 7) {
                            TvActionButton(
                                label = "SEARCH",
                                isPrimary = true,
                                onClick = { onExecuteSearch(query) },
                                modifier = Modifier.weight((7 - rowKeys.size).toFloat()),
                                testTag = "search_submit_button"
                            )
                        }
                    }
                }
            }

            if (searchHistory.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Searches",
                        style = MaterialTheme.typography.labelLarge,
                        color = YtTvTextSecondary
                    )
                    TvChipButton(
                        label = "Clear",
                        selected = false,
                        onClick = onClearHistory
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(searchHistory.take(5), key = { it }) { item ->
                        TvChipButton(
                            label = item,
                            selected = item.equals(query, ignoreCase = true),
                            onClick = {
                                onQueryChange(item)
                                onExecuteSearch(item)
                            }
                        )
                    }
                }
            }
        }

        // Right Search Results Area
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            YourTubeBrandHeader(
                title = if (query.isBlank()) "Search YourTube" else "Results for \"$query\"",
                subtitle = "Videos & Channels"
            )

            when {
                isSearching -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = YtTvRed)
                    }
                }
                !errorMessage.isNullOrBlank() -> {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodyLarge,
                        color = YtTvRed
                    )
                }
                videoResults.isEmpty() && channelResults.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Use the on-screen D-pad keyboard or Voice button to search videos and channels.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = YtTvTextSecondary
                        )
                    }
                }
                else -> {
                    if (channelResults.isNotEmpty()) {
                        Text(
                            text = "Channels",
                            style = MaterialTheme.typography.titleMedium,
                            color = YtTvTextSecondary,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 14.dp)
                        ) {
                            items(channelResults, key = { it.id }) { ch ->
                                TvChannelCard(channel = ch, onClick = { onOpenChannel(ch.id) })
                            }
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(videoResults, key = { it.id }) { video ->
                            TvVideoCard(
                                video = video,
                                onClick = { onOpenVideo(video, videoResults) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvKeyCharButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        color = if (focused) YtTvFocusWhite else YtTvChipSurface,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .height(42.dp)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (focused) Color.Black else YtTvTextPrimary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun TvKeyIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        color = if (focused) YtTvFocusWhite else YtTvChipSurface,
        shape = RoundedCornerShape(8.dp),
        border = if (focused) BorderStroke(1.dp, YtTvRed) else null,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(44.dp)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (focused) Color.Black else YtTvTextPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
