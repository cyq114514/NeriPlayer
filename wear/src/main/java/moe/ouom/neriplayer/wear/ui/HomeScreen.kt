package moe.ouom.neriplayer.wear.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import moe.ouom.neriplayer.core.player.PlayerManager

@Composable
fun HomeScreen(
    onOpenPlayer: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val scrollState = rememberTransformingLazyColumnState()
    val currentSong by PlayerManager.currentSongFlow.collectAsStateWithLifecycle()
    val isPlaying by PlayerManager.isPlayingFlow.collectAsStateWithLifecycle()

    AppScaffold {
        ScreenScaffold(
            scrollState = scrollState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("wear_home")
        ) { contentPadding ->
            TransformingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = scrollState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item(key = "header") {
                    ListHeader { Text("NeriPlayer") }
                }
                item(key = "playing") {
                    val song = currentSong
                    WearMenuCard(
                        title = song?.name ?: "未在播放",
                        subtitle = when {
                            song == null -> "点击进入播放界面"
                            isPlaying -> "正在播放 · ${song.artist}"
                            else -> "已暂停 · ${song.artist}"
                        },
                        icon = Icons.Filled.PlayArrow,
                        onClick = onOpenPlayer,
                        modifier = Modifier.testTag("home_playing")
                    )
                }
                item(key = "search") {
                    WearMenuCard(
                        title = "音乐搜索",
                        subtitle = "B站 / 网易云",
                        icon = Icons.Filled.Search,
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("home_search")
                    )
                }
                item(key = "playlists") {
                    WearMenuCard(
                        title = "歌单",
                        subtitle = "本地歌单与收藏",
                        icon = Icons.Filled.List,
                        onClick = onOpenPlaylists,
                        modifier = Modifier.testTag("home_playlists")
                    )
                }
                item(key = "settings") {
                    WearMenuCard(
                        title = "设置",
                        subtitle = "音质 / 关于 / 开源协议",
                        icon = Icons.Filled.Settings,
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings")
                    )
                }
            }
        }
    }
}
