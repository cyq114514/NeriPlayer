package moe.ouom.neriplayer.wear.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.CompactButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import moe.ouom.neriplayer.core.player.PlayerManager
import moe.ouom.neriplayer.data.history.toSongItem
import moe.ouom.neriplayer.wear.data.WearPlayback
import moe.ouom.neriplayer.wear.data.formatDurationMs
import moe.ouom.neriplayer.wear.wiring.WearContainer

@Composable
fun HistoryScreen(onPlayed: () -> Unit) {
    val context = LocalContext.current
    val scrollState = rememberTransformingLazyColumnState()
    val history by WearContainer.playHistoryRepo.historyFlow.collectAsStateWithLifecycle()
    val songs = remember(history) { history.map { it.toSongItem() } }
    var confirmClear by remember { mutableStateOf(false) }

    AppScaffold {
        ScreenScaffold(
            scrollState = scrollState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("wear_history")
        ) { contentPadding ->
            TransformingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = scrollState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item(key = "header") {
                    ListHeader {
                        Text(if (songs.isEmpty()) "最近播放" else "最近播放 ${songs.size}")
                    }
                }
                if (songs.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = "暂无播放记录",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("history_empty")
                        )
                    }
                } else {
                    item(key = "clear") {
                        CompactButton(
                            onClick = { confirmClear = true },
                            label = { Text("清空历史") },
                            modifier = Modifier.testTag("history_clear")
                        )
                    }
                    itemsIndexed(
                        items = songs,
                        key = { index, song -> "history:${song.channelId}:${song.id}:$index" }
                    ) { index, song ->
                        WearMenuCard(
                            title = song.name,
                            subtitle = buildString {
                                append(song.artist)
                                if (song.durationMs > 0L) {
                                    append(" · ")
                                    append(formatDurationMs(song.durationMs))
                                }
                            },
                            onClick = {
                                PlayerManager.playPlaylist(songs, index)
                                WearPlayback.startService(context, "wear_history")
                                onPlayed()
                            },
                            modifier = Modifier.testTag("history_item_$index")
                        )
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            visible = true,
            onDismissRequest = { confirmClear = false },
            title = { Text("清空播放历史") },
            text = { Text("将清除本地最近播放记录") },
            confirmButton = {
                Button(
                    onClick = {
                        WearContainer.playHistoryRepo.clear()
                        confirmClear = false
                    }
                ) {
                    Text("清空")
                }
            },
            dismissButton = {
                Button(onClick = { confirmClear = false }) {
                    Text("取消")
                }
            }
        )
    }
}
