package moe.ouom.neriplayer.wear.ui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import moe.ouom.neriplayer.common.logging.NPLogger
import moe.ouom.neriplayer.core.player.PlayerManager
import moe.ouom.neriplayer.data.model.playback.PlaybackCommandSource
import moe.ouom.neriplayer.data.model.playback.PlayerEvent
import moe.ouom.neriplayer.wear.data.WearPlayback

private object WearRoutes {
    const val HOME = "home"
    const val PLAYER = "player"
    const val LYRICS = "lyrics"
    const val QUEUE = "queue"
    const val SEARCH = "search"
    const val PLAYLISTS = "playlists"
    const val PLAYLIST_DETAIL = "playlist/{playlistId}"
    const val SETTINGS = "settings"
    const val QUALITY = "quality"
    const val ABOUT = "about"
    const val LICENSE = "license"

    fun playlistDetail(playlistId: Long): String = "playlist/$playlistId"
}

@Composable
fun WearApp() {
    WearTheme {
        val context = LocalContext.current
        val application = context.applicationContext as Application
        val navController = rememberSwipeDismissableNavController()

        var playerReady by remember { mutableStateOf(false) }
        var initError by remember { mutableStateOf<String?>(null) }
        var notice by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(Unit) {
            try {
                WearPlayback.initializePlayer(application)
                playerReady = true
            } catch (e: Throwable) {
                NPLogger.e("WearApp", "播放器初始化失败", e)
                initError = e.message?.takeIf { it.isNotBlank() } ?: "播放器初始化失败"
            }

            launch(Dispatchers.Main.immediate) {
                PlayerManager.playbackCommandFlow.collect { command ->
                    if (command.source == PlaybackCommandSource.LOCAL) {
                        WearPlayback.syncServiceForLocalCommand(context, command.type)
                    }
                }
            }
            launch(Dispatchers.Main.immediate) {
                PlayerManager.playerEventFlow.collect { event ->
                    notice = when (event) {
                        is PlayerEvent.ShowError -> event.message
                        is PlayerEvent.ShowNotice -> event.message
                        is PlayerEvent.ShowLoginPrompt -> event.message
                        is PlayerEvent.StoragePermissionLost -> "存储权限已失效"
                    }
                }
            }

            if (PlayerManager.hasItems() && PlayerManager.shouldBootstrapPlaybackServiceOnAppLaunch()) {
                WearPlayback.startService(context, "wear_bootstrap")
            }
        }

        LaunchedEffect(notice) {
            if (notice != null) {
                delay(2500L)
                notice = null
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            SwipeDismissableNavHost(
                navController = navController,
                startDestination = WearRoutes.HOME,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(WearRoutes.HOME) {
                    HomeScreen(
                        onOpenPlayer = { navController.navigate(WearRoutes.PLAYER) },
                        onOpenSearch = { navController.navigate(WearRoutes.SEARCH) },
                        onOpenPlaylists = { navController.navigate(WearRoutes.PLAYLISTS) },
                        onOpenSettings = { navController.navigate(WearRoutes.SETTINGS) }
                    )
                }
                composable(WearRoutes.PLAYER) {
                    PlayerScreen(
                        onOpenLyrics = { navController.navigate(WearRoutes.LYRICS) },
                        onOpenQueue = { navController.navigate(WearRoutes.QUEUE) },
                        onOpenSearch = { navController.navigate(WearRoutes.SEARCH) }
                    )
                }
                composable(WearRoutes.LYRICS) {
                    LyricsScreen()
                }
                composable(WearRoutes.QUEUE) {
                    QueueScreen()
                }
                composable(WearRoutes.SEARCH) {
                    SearchScreen(
                        playerReady = playerReady,
                        onPlayed = { navController.navigate(WearRoutes.PLAYER) }
                    )
                }
                composable(WearRoutes.PLAYLISTS) {
                    PlaylistsScreen(
                        onOpenPlaylist = { playlistId ->
                            navController.navigate(WearRoutes.playlistDetail(playlistId))
                        }
                    )
                }
                composable(
                    route = WearRoutes.PLAYLIST_DETAIL,
                    arguments = listOf(navArgument("playlistId") { type = NavType.LongType })
                ) { entry ->
                    PlaylistDetailScreen(
                        playlistId = entry.arguments?.getLong("playlistId") ?: -1L,
                        onPlayed = { navController.navigate(WearRoutes.PLAYER) }
                    )
                }
                composable(WearRoutes.SETTINGS) {
                    SettingsScreen(
                        onOpenQuality = { navController.navigate(WearRoutes.QUALITY) },
                        onOpenAbout = { navController.navigate(WearRoutes.ABOUT) },
                        onOpenLicense = { navController.navigate(WearRoutes.LICENSE) }
                    )
                }
                composable(WearRoutes.QUALITY) {
                    QualityScreen(onBack = { navController.popBackStack() })
                }
                composable(WearRoutes.ABOUT) {
                    AboutScreen()
                }
                composable(WearRoutes.LICENSE) {
                    LicenseScreen()
                }
            }

            val currentNotice = notice
            if (currentNotice != null) {
                Text(
                    text = currentNotice,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
            }
        }

        val error = initError
        if (error != null) {
            AlertDialog(
                visible = true,
                onDismissRequest = { initError = null },
                title = { Text("播放器初始化失败") },
                text = { Text(error) },
                confirmButton = {
                    Button(onClick = { initError = null }) {
                        Text("知道了")
                    }
                }
            )
        }
    }
}
