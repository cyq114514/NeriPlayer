package moe.ouom.neriplayer.wear.data

import android.app.Application
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.ouom.neriplayer.common.logging.NPLogger
import moe.ouom.neriplayer.core.player.PlayerManager
import moe.ouom.neriplayer.core.player.policy.command.shouldSyncPlaybackServiceForLocalPlaybackCommand
import moe.ouom.neriplayer.core.player.persistence.RestoredPlayerStatePreload
import moe.ouom.neriplayer.core.player.persistence.preloadRestoredPlayerState
import moe.ouom.neriplayer.core.player.service.AudioPlayerService
import moe.ouom.neriplayer.data.model.settings.playback.PlaybackPreferenceSnapshot
import moe.ouom.neriplayer.data.settings.playback.readPlaybackPreferenceSnapshot

/**
 * 手表端播放入口：
 * - 复用上游 PlayerManager 初始化流程（先在 IO 预读偏好与上次播放状态，再在主线程初始化播放器）
 * - 播放命令发出后拉起上游 AudioPlayerService，保证切到后台仍能继续播放
 */
object WearPlayback {
    private const val TAG = "WearPlayback"
    private const val LOCAL_COMMAND_SOURCE_PREFIX = "wear_local_command_"

    suspend fun initializePlayer(app: Application) {
        val (preferences, preloaded) = withContext(Dispatchers.IO) {
            val prefs = runCatching { readPlaybackPreferenceSnapshot(app) }
                .onFailure { NPLogger.w(TAG, "读取播放偏好失败，使用默认值", it) }
                .getOrElse { PlaybackPreferenceSnapshot() }
            val state = runCatching {
                preloadRestoredPlayerState(
                    app = app,
                    keepLastPlaybackProgressEnabled = prefs.keepLastPlaybackProgress,
                    keepPlaybackModeStateEnabled = prefs.keepPlaybackModeState
                )
            }.onFailure { NPLogger.w(TAG, "预读播放状态失败，回退到普通恢复", it) }
                .getOrElse { RestoredPlayerStatePreload.NeedsFallback }
            prefs to state
        }
        // ExoPlayer 强制要求在创建它的主线程上访问；显式切回主线程，避免调用方协程上下文不是 Main 时初始化失败
        withContext(Dispatchers.Main.immediate) {
            PlayerManager.initializePreloadedRestoration(app, preferences, preloaded)
        }
        check(PlayerManager.isPlayerInitialized()) { "播放器初始化未完成" }
        NPLogger.i(TAG, "Player initialized: hasItems=${PlayerManager.hasItems()}")
    }

    fun startService(context: Context, source: String) {
        val started = runCatching {
            AudioPlayerService.startSyncService(context, source)
        }.onFailure { NPLogger.w(TAG, "启动播放服务失败 source=$source", it) }
            .getOrDefault(false)
        if (!started) NPLogger.d(TAG, "播放服务暂未启动 source=$source")
    }

    fun syncServiceForLocalCommand(context: Context, commandType: String) {
        if (!shouldSyncPlaybackServiceForLocalPlaybackCommand(commandType)) return
        if (!PlayerManager.hasItems()) return
        startService(context, LOCAL_COMMAND_SOURCE_PREFIX + commandType.lowercase())
    }
}
