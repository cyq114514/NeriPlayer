package moe.ouom.neriplayer.wear.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.CompactButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import moe.ouom.neriplayer.common.logging.NPLogger
import moe.ouom.neriplayer.core.player.PlayerManager
import moe.ouom.neriplayer.data.model.lyrics.LyricEntry

private const val USER_SCROLL_PAUSE_MS = 4_000L

@Composable
fun LyricsScreen() {
    val scrollState = rememberTransformingLazyColumnState()
    val scope = rememberCoroutineScope()
    val currentSong by PlayerManager.currentSongFlow.collectAsStateWithLifecycle()
    val positionMs by PlayerManager.playbackPositionFlow.collectAsStateWithLifecycle()

    var lyrics by remember { mutableStateOf<List<LyricEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var autoScrollPaused by remember { mutableStateOf(false) }
    var isProgrammaticScroll by remember { mutableStateOf(false) }

    val song = currentSong
    val songKey = song?.let { "${it.channelId}:${it.id}:${it.audioId}" }

    LaunchedEffect(songKey) {
        autoScrollPaused = false
        if (song == null) {
            lyrics = emptyList()
            loading = false
            errorMessage = null
            return@LaunchedEffect
        }
        loading = true
        errorMessage = null
        lyrics = emptyList()
        try {
            lyrics = PlayerManager.getLyrics(song)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            NPLogger.w("WearLyrics", "歌词加载失败 song=${song.name}", e)
            errorMessage = e.message?.takeIf { it.isNotBlank() } ?: "歌词加载失败"
        } finally {
            loading = false
        }
    }

    val activeIndex = remember(lyrics, positionMs) {
        var found = -1
        for (index in lyrics.indices) {
            if (lyrics[index].startTimeMs <= positionMs) found = index else break
        }
        found
    }

    // 用户手动滑动歌词时暂停自动跟随 4 秒，避免浏览前后句时被强行拉回
    LaunchedEffect(scrollState.isScrollInProgress) {
        if (scrollState.isScrollInProgress && !isProgrammaticScroll) {
            autoScrollPaused = true
        } else if (!scrollState.isScrollInProgress && autoScrollPaused) {
            delay(USER_SCROLL_PAUSE_MS)
            autoScrollPaused = false
        }
    }

    LaunchedEffect(activeIndex, lyrics, autoScrollPaused) {
        if (!autoScrollPaused && lyrics.isNotEmpty() && activeIndex >= 0) {
            isProgrammaticScroll = true
            try {
                scrollState.animateScrollToItem(activeIndex)
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    AppScaffold {
        ScreenScaffold(
            scrollState = scrollState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("wear_lyrics")
        ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    song == null -> LyricsPlaceholder("暂无播放内容")
                    loading -> Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        Text(
                            text = "歌词加载中…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    errorMessage != null -> Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "歌词加载失败",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyExtraSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    lyrics.isEmpty() -> LyricsPlaceholder("暂无歌词")

                    else -> {
                        TransformingLazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            state = scrollState,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            itemsIndexed(
                                items = lyrics,
                                key = { index, _ -> "lyric:$index" }
                            ) { index, entry ->
                                val active = index == activeIndex
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            autoScrollPaused = false
                                            PlayerManager.seekTo(entry.startTimeMs)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("lyric_line_$index"),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = entry.text.ifBlank { "……" },
                                        textAlign = TextAlign.Center,
                                        style = if (active) {
                                            MaterialTheme.typography.titleSmall
                                        } else {
                                            MaterialTheme.typography.bodyMedium
                                        },
                                        fontWeight = if (active) FontWeight.Bold else null,
                                        color = if (active) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                    val translation = entry.translation
                                    if (!translation.isNullOrBlank()) {
                                        Text(
                                            text = translation,
                                            textAlign = TextAlign.Center,
                                            style = MaterialTheme.typography.bodyExtraSmall,
                                            color = if (active) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (autoScrollPaused && activeIndex >= 0) {
                            CompactButton(
                                onClick = {
                                    autoScrollPaused = false
                                    scope.launch {
                                        isProgrammaticScroll = true
                                        try {
                                            scrollState.animateScrollToItem(activeIndex)
                                        } finally {
                                            isProgrammaticScroll = false
                                        }
                                    }
                                },
                                label = { Text("回到当前") },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 10.dp)
                                    .testTag("lyrics_recenter")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsPlaceholder(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
