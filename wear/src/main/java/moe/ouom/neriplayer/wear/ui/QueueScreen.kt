package moe.ouom.neriplayer.wear.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import moe.ouom.neriplayer.core.player.PlayerManager
import moe.ouom.neriplayer.data.identity.sameIdentityAs
import moe.ouom.neriplayer.wear.R
import moe.ouom.neriplayer.wear.data.WearPlayback

@Composable
fun QueueScreen() {
    val context = LocalContext.current
    val scrollState = rememberTransformingLazyColumnState()
    val queue by PlayerManager.currentQueueFlow.collectAsStateWithLifecycle()
    val currentSong by PlayerManager.currentSongFlow.collectAsStateWithLifecycle()

    // 进入队列页时自动滚动定位到正在播放的曲目
    LaunchedEffect(Unit) {
        val activeIndex = queue.indexOfFirst { song -> currentSong?.sameIdentityAs(song) == true }
        if (activeIndex > 0) {
            scrollState.scrollToItem(activeIndex + 1)
        }
    }

    AppScaffold {
        ScreenScaffold(
            scrollState = scrollState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("wear_queue")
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
                        Text(if (queue.isEmpty()) "播放队列" else "播放队列 ${queue.size}")
                    }
                }
                if (queue.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = "队列为空",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("queue_empty")
                        )
                    }
                } else {
                    itemsIndexed(
                        items = queue,
                        key = { index, song -> "queue:$index:${song.channelId}:${song.id}" }
                    ) { index, song ->
                        val active = currentSong?.sameIdentityAs(song) == true
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            WearMenuCard(
                                title = song.name,
                                subtitle = if (active) "正在播放 · ${song.artist}" else song.artist,
                                onClick = {
                                    PlayerManager.playFromQueue(index)
                                    WearPlayback.startService(context, "wear_queue")
                                },
                                colors = if (active) {
                                    CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                } else {
                                    CardDefaults.cardColors()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("queue_item_$index")
                            )
                            IconButton(
                                onClick = { PlayerManager.removeQueueItem(index) },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("queue_remove_$index")
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_wear_delete),
                                    contentDescription = "移出队列",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
