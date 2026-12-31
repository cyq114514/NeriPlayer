package moe.ouom.neriplayer.wear.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.CompactButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import kotlinx.coroutines.CancellationException
import moe.ouom.neriplayer.common.logging.NPLogger
import moe.ouom.neriplayer.core.player.PlayerManager
import moe.ouom.neriplayer.data.model.SongItem
import moe.ouom.neriplayer.wear.data.WearAccountStore
import moe.ouom.neriplayer.wear.data.WearCloudPlatform
import moe.ouom.neriplayer.wear.data.WearPlayback
import moe.ouom.neriplayer.wear.data.formatDurationMs

@Composable
fun PlaylistsScreen(
    onOpenPlaylist: (Long) -> Unit,
    onOpenCloudPlaylist: (WearCloudPlatform, Long) -> Unit,
    onOpenAccounts: () -> Unit
) {
    val scrollState = rememberTransformingLazyColumnState()
    val playlists by PlayerManager.playlistsFlow.collectAsStateWithLifecycle()
    val accountState by WearAccountStore.accountState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        WearAccountStore.ensureObserving()
    }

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
                    ListHeader { Text("本地歌单") }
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

                if (accountState.neteaseLoggedIn) {
                    item(key = "netease_header") {
                        ListHeader { Text("网易云歌单") }
                    }
                    when {
                        accountState.neteaseLoading && accountState.neteasePlaylists.isEmpty() -> {
                            item(key = "netease_loading") {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            }
                        }

                        accountState.neteaseError != null && accountState.neteasePlaylists.isEmpty() -> {
                            item(key = "netease_error") {
                                CompactButton(
                                    onClick = { WearAccountStore.refreshNeteasePlaylists() },
                                    label = { Text("重试拉取网易云歌单") }
                                )
                            }
                        }

                        else -> {
                            itemsIndexed(
                                items = accountState.neteasePlaylists,
                                key = { _, item -> "netease_pl:${item.id}" }
                            ) { _, item ->
                                WearMenuCard(
                                    title = item.name,
                                    subtitle = "${item.trackCount} 首 · 网易云",
                                    onClick = { onOpenCloudPlaylist(WearCloudPlatform.NETEASE, item.id) },
                                    modifier = Modifier.testTag("cloud_netease_${item.id}")
                                )
                            }
                        }
                    }
                }

                if (accountState.biliLoggedIn) {
                    item(key = "bili_header") {
                        ListHeader { Text("B站收藏夹") }
                    }
                    when {
                        accountState.biliLoading && accountState.biliPlaylists.isEmpty() -> {
                            item(key = "bili_loading") {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            }
                        }

                        accountState.biliError != null && accountState.biliPlaylists.isEmpty() -> {
                            item(key = "bili_error") {
                                CompactButton(
                                    onClick = { WearAccountStore.refreshBiliPlaylists() },
                                    label = { Text("重试拉取 B站收藏夹") }
                                )
                            }
                        }

                        else -> {
                            itemsIndexed(
                                items = accountState.biliPlaylists,
                                key = { _, item -> "bili_pl:${item.id}" }
                            ) { _, item ->
                                WearMenuCard(
                                    title = item.name,
                                    subtitle = "${item.trackCount} 个视频 · B站",
                                    onClick = { onOpenCloudPlaylist(WearCloudPlatform.BILIBILI, item.id) },
                                    modifier = Modifier.testTag("cloud_bili_${item.id}")
                                )
                            }
                        }
                    }
                }

                if (!accountState.neteaseLoggedIn || !accountState.biliLoggedIn) {
                    item(key = "cloud_login_entry") {
                        WearMenuCard(
                            title = "扫码同步云端歌单",
                            subtitle = "登录网易云 / B站",
                            onClick = onOpenAccounts,
                            modifier = Modifier.testTag("playlists_accounts")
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

@Composable
fun CloudPlaylistDetailScreen(
    platform: WearCloudPlatform,
    playlistId: Long,
    onPlayed: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberTransformingLazyColumnState()
    var title by remember { mutableStateOf("${platform.label}歌单") }
    var songs by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reloadNonce by remember { mutableStateOf(0) }

    LaunchedEffect(platform, playlistId, reloadNonce) {
        loading = true
        errorMessage = null
        try {
            val (resolvedTitle, loadedSongs) = WearAccountStore.loadCloudPlaylistSongs(platform, playlistId)
            if (!resolvedTitle.isNullOrBlank()) title = resolvedTitle
            songs = loadedSongs
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            NPLogger.w("WearCloudPlaylist", "加载云端歌单失败 platform=$platform id=$playlistId", e)
            errorMessage = e.message?.takeIf { it.isNotBlank() } ?: "加载歌单失败"
        } finally {
            loading = false
        }
    }

    AppScaffold {
        ScreenScaffold(
            scrollState = scrollState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("wear_cloud_playlist_detail")
        ) { contentPadding ->
            TransformingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = scrollState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item(key = "header") {
                    ListHeader { Text(title) }
                }
                when {
                    loading -> item(key = "loading") {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp))
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "加载中…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    errorMessage != null -> item(key = "error") {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            CompactButton(
                                onClick = { reloadNonce++ },
                                label = { Text("重试") }
                            )
                        }
                    }

                    songs.isEmpty() -> item(key = "empty") {
                        Text(
                            text = "歌单暂无可播放曲目",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    else -> itemsIndexed(
                        items = songs,
                        key = { index, song -> "cloud_song:$index:${song.channelId}:${song.id}" }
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
                                WearPlayback.startService(context, "wear_cloud_playlist")
                                onPlayed()
                            },
                            modifier = Modifier.testTag("cloud_song_$index")
                        )
                    }
                }
            }
        }
    }
}
