package moe.ouom.neriplayer.wear.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import moe.ouom.neriplayer.core.player.PlayerManager
import moe.ouom.neriplayer.wear.data.WearPlayback

@Composable
fun PlaylistsScreen(onOpenPlaylist: (Long) -> Unit) {
    val scrollState = rememberTransformingLazyColumnState()
    val playlists by PlayerManager.playlistsFlow.collectAsStateWithLifecycle()

    AppScaffold {
        ScreenScaffold(
            scrollState = scrollState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("wear_playlists")
        ) { contentPadding ->
            TransformingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = scrollState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item(key = "header") {
                    ListHeader { Text("歌单") }
                }
                if (playlists.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = "暂无本地歌单",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("playlists_empty")
                        )
                    }
                } else {
                    itemsIndexed(
                        items = playlists,
                        key = { _, playlist -> "playlist:${playlist.id}" }
                    ) { _, playlist ->
                        WearMenuCard(
                            title = playlist.name,
                            subtitle = "${playlist.songs.size} 首歌曲",
                            onClick = { onOpenPlaylist(playlist.id) },
                            modifier = Modifier.testTag("playlist_item_${playlist.id}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PlaylistDetailScreen(
    playlistId: Long,
    onPlayed: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberTransformingLazyColumnState()
    val playlists by PlayerManager.playlistsFlow.collectAsStateWithLifecycle()
    val playlist = playlists.firstOrNull { it.id == playlistId }
    val songs = playlist?.songs.orEmpty()

    AppScaffold {
        ScreenScaffold(
            scrollState = scrollState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("wear_playlist_detail")
        ) { contentPadding ->
            TransformingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = scrollState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item(key = "header") {
                    ListHeader { Text(playlist?.name ?: "歌单") }
                }
                when {
                    playlist == null -> item(key = "missing") {
                        Text(
                            text = "歌单不存在",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    songs.isEmpty() -> item(key = "empty") {
                        Text(
                            text = "歌单为空",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("playlist_detail_empty")
                        )
                    }

                    else -> itemsIndexed(
                        items = songs,
                        key = { index, song -> "song:$index:${song.channelId}:${song.id}" }
                    ) { index, song ->
                        WearMenuCard(
                            title = song.name,
                            subtitle = song.artist,
                            onClick = {
                                PlayerManager.playLocalPlaylist(playlist.id, songs, index)
                                WearPlayback.startService(context, "wear_playlist")
                                onPlayed()
                            },
                            modifier = Modifier.testTag("playlist_song_$index")
                        )
                    }
                }
            }
        }
    }
}
