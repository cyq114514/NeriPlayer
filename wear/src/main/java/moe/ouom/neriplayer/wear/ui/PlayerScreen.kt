package moe.ouom.neriplayer.wear.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.CompactButton
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import moe.ouom.neriplayer.core.player.PlayerManager
import moe.ouom.neriplayer.wear.R
import moe.ouom.neriplayer.wear.data.WearFavorites
import moe.ouom.neriplayer.wear.data.WearPlayback
import moe.ouom.neriplayer.wear.data.formatDurationMs

@Composable
fun PlayerScreen(
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenVolume: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberTransformingLazyColumnState()
    val currentSong by PlayerManager.currentSongFlow.collectAsStateWithLifecycle()
    val isPlaying by PlayerManager.isPlayingFlow.collectAsStateWithLifecycle()
    val positionMs by PlayerManager.playbackPositionFlow.collectAsStateWithLifecycle()
    val playbackDurationMs by PlayerManager.playbackDurationFlow.collectAsStateWithLifecycle()
    val queue by PlayerManager.currentQueueFlow.collectAsStateWithLifecycle()
    val playlists by PlayerManager.playlistsFlow.collectAsStateWithLifecycle()
    val isFavorited = remember(playlists, currentSong) {
        WearFavorites.isSongFavorited(playlists, currentSong, context)
    }

    AppScaffold {
        ScreenScaffold(
            scrollState = scrollState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("wear_player")
        ) { contentPadding ->
            TransformingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = scrollState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val song = currentSong
                if (song == null) {
                    item(key = "empty_header") {
                        ListHeader { Text("正在播放") }
                    }
                    item(key = "empty_text") {
                        Text(
                            text = "暂无播放内容",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                    item(key = "empty_search") {
                        CompactButton(
                            onClick = onOpenSearch,
                            label = { Text("去搜索音乐") },
                            modifier = Modifier.testTag("player_empty_search")
                        )
                    }
                    item(key = "empty_shortcuts") {
                        PlayerShortcutRow(
                            queueSize = queue.size,
                            onOpenLyrics = onOpenLyrics,
                            onOpenQueue = onOpenQueue
                        )
                    }
                } else {
                    val durationMs = maxOf(playbackDurationMs, song.durationMs).coerceAtLeast(0L)
                    item(key = "cover") {
                        WearCoverArt(
                            coverUrl = song.coverUrl,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .testTag("player_cover"),
                            size = 104.dp
                        )
                    }
                    item(key = "title") {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = song.name,
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("player_title")
                            )
                            Text(
                                text = song.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    item(key = "progress") {
                        SeekBar(
                            positionMs = positionMs,
                            durationMs = durationMs,
                            onSeek = { targetMs ->
                                if (durationMs > 0L) PlayerManager.seekTo(targetMs)
                            }
                        )
                    }
                    item(key = "times") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatDurationMs(positionMs),
                                style = MaterialTheme.typography.bodyExtraSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatDurationMs(durationMs),
                                style = MaterialTheme.typography.bodyExtraSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    item(key = "controls") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    PlayerManager.previous()
                                    WearPlayback.startService(context, "wear_player_previous")
                                },
                                modifier = Modifier.testTag("player_previous")
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_wear_skip_previous),
                                    contentDescription = "上一曲"
                                )
                            }
                            FilledIconButton(
                                onClick = {
                                    PlayerManager.togglePlayPause()
                                    WearPlayback.startService(context, "wear_player_toggle")
                                },
                                modifier = Modifier.testTag("player_play_pause")
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (isPlaying) R.drawable.ic_wear_pause else R.drawable.ic_wear_play
                                    ),
                                    contentDescription = if (isPlaying) "暂停" else "播放"
                                )
                            }
                            IconButton(
                                onClick = {
                                    PlayerManager.next()
                                    WearPlayback.startService(context, "wear_player_next")
                                },
                                modifier = Modifier.testTag("player_next")
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_wear_skip_next),
                                    contentDescription = "下一曲"
                                )
                            }
                        }
                    }
                    item(key = "secondary_actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CompactButton(
                                onClick = { WearFavorites.toggleCurrentSong() },
                                icon = {
                                    Icon(
                                        painter = painterResource(
                                            if (isFavorited) R.drawable.ic_wear_favorite else R.drawable.ic_wear_favorite_border
                                        ),
                                        contentDescription = if (isFavorited) "取消喜欢" else "喜欢",
                                        tint = if (isFavorited) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                },
                                label = { Text(if (isFavorited) "已喜欢" else "喜欢") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("player_favorite")
                            )
                            CompactButton(
                                onClick = onOpenVolume,
                                icon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_wear_volume),
                                        contentDescription = "音量"
                                    )
                                },
                                label = { Text("音量") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("player_volume")
                            )
                        }
                    }
                    item(key = "shortcuts") {
                        PlayerShortcutRow(
                            queueSize = queue.size,
                            onOpenLyrics = onOpenLyrics,
                            onOpenQueue = onOpenQueue,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerShortcutRow(
    queueSize: Int,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CompactButton(
            onClick = onOpenLyrics,
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_wear_lyrics),
                    contentDescription = null
                )
            },
            label = { Text("歌词") },
            modifier = Modifier
                .weight(1f)
                .testTag("player_lyrics")
        )
        CompactButton(
            onClick = onOpenQueue,
            icon = {
                Icon(
                    imageVector = Icons.Filled.List,
                    contentDescription = null
                )
            },
            label = {
                Text(
                    text = if (queueSize > 0) "队列 $queueSize" else "队列",
                    maxLines = 1
                )
            },
            modifier = Modifier
                .weight(1f)
                .testTag("player_queue")
        )
    }
}

/**
 * 防右滑返回冲突的进度条：在进度条热区内主动消费横向指针事件，
 * 同时支持点击定位与拖动预览后松手跳转，避免向右拖动触发 SwipeDismissableNavHost 返回。
 */
@Composable
private fun SeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit
) {
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val liveFraction = if (durationMs > 0L) {
        dragFraction ?: (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val progressColor = MaterialTheme.colorScheme.primary
    val thumbColor = MaterialTheme.colorScheme.onSurface

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .testTag("player_progress")
            .pointerInput(durationMs) {
                if (durationMs <= 0L) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (size.width <= 0) return@awaitEachGesture
                    down.consume()
                    var latestFraction = (down.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    dragFraction = latestFraction
                    val completed = drag(down.id) { change ->
                        change.consume()
                        latestFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        dragFraction = latestFraction
                    }
                    if (completed) {
                        onSeek((durationMs * latestFraction).toLong())
                    }
                    dragFraction = null
                }
            }
    ) {
        val centerY = this.size.height / 2f
        val trackHeightPx = 6.dp.toPx()
        val thumbRadiusPx = 7.dp.toPx()
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, centerY - trackHeightPx / 2f),
            size = Size(this.size.width, trackHeightPx),
            cornerRadius = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)
        )
        val progressWidth = this.size.width * liveFraction
        if (progressWidth > 0f) {
            drawRoundRect(
                color = progressColor,
                topLeft = Offset(0f, centerY - trackHeightPx / 2f),
                size = Size(progressWidth, trackHeightPx),
                cornerRadius = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)
            )
        }
        val thumbX = (this.size.width * liveFraction)
            .coerceIn(thumbRadiusPx, (this.size.width - thumbRadiusPx).coerceAtLeast(thumbRadiusPx))
        drawCircle(
            color = thumbColor,
            radius = thumbRadiusPx,
            center = Offset(thumbX, centerY)
        )
    }
}
