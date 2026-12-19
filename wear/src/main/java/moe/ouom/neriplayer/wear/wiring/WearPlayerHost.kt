package moe.ouom.neriplayer.wear.wiring

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.graphics.drawable.toBitmap
import coil.Coil
import coil.request.ImageRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import moe.ouom.neriplayer.core.player.host.PlayerDependencies
import moe.ouom.neriplayer.core.player.host.PlayerDownloadAccess
import moe.ouom.neriplayer.core.player.host.PlayerEnvironment
import moe.ouom.neriplayer.core.player.host.PlayerListenTogetherAccess
import moe.ouom.neriplayer.core.player.host.PlayerPresentationHost
import moe.ouom.neriplayer.core.player.host.PlayerRepositoryDependencies
import moe.ouom.neriplayer.core.player.presentation.widget.PlaybackWidgetState
import moe.ouom.neriplayer.data.local.media.source.ResolvedLocalMediaSource
import moe.ouom.neriplayer.data.model.SongItem
import moe.ouom.neriplayer.data.model.ltw.room.ListenTogetherRoomState
import moe.ouom.neriplayer.data.model.ltw.session.ListenTogetherSessionState
import moe.ouom.neriplayer.data.model.playback.storage.PlayerDownloadedArtwork
import moe.ouom.neriplayer.data.model.playback.storage.PlayerDownloadedLyrics
import moe.ouom.neriplayer.data.model.playback.storage.PlayerDownloadedMetadataSyncOutcome
import moe.ouom.neriplayer.data.model.playback.storage.PlayerLocalPlaybackResolution
import moe.ouom.neriplayer.data.model.playback.storage.PlayerMetadataClearRequest
import moe.ouom.neriplayer.data.model.system.BackgroundBehaviorAllowance
import moe.ouom.neriplayer.platform.bilibili.api.client.BiliClient
import moe.ouom.neriplayer.platform.bilibili.auth.BiliCookieRepository
import moe.ouom.neriplayer.platform.bilibili.playback.BiliPlaybackRepository
import moe.ouom.neriplayer.platform.bilibili.skip.BiliVideoSkipRepository
import moe.ouom.neriplayer.platform.bilibili.skip.sponsorblock.BiliSponsorBlockRepository
import moe.ouom.neriplayer.platform.lyrics.repository.AmllLyricsRepository
import moe.ouom.neriplayer.platform.lyrics.repository.EditableLyricsMatcher
import moe.ouom.neriplayer.platform.lyrics.repository.LrcLibLyricsRepository
import moe.ouom.neriplayer.platform.lyrics.repository.QQMusicLyricsRepository
import moe.ouom.neriplayer.platform.netease.api.client.NeteaseClient
import moe.ouom.neriplayer.platform.netease.auth.NeteaseCookieRepository
import moe.ouom.neriplayer.platform.search.api.client.CloudMusicSearchApi
import moe.ouom.neriplayer.platform.youtube.api.client.YouTubeMusicClient
import moe.ouom.neriplayer.platform.youtube.auth.YouTubeAuthRepository
import moe.ouom.neriplayer.platform.youtube.repository.YouTubeMusicPlaybackRepository
import moe.ouom.neriplayer.data.history.PlayHistoryRepository
import moe.ouom.neriplayer.data.playlist.usage.LocalPlaylistPlaybackStatsRepository
import moe.ouom.neriplayer.data.playlist.usage.PlaylistUsageRepository
import moe.ouom.neriplayer.data.settings.SettingsRepository
import moe.ouom.neriplayer.data.stats.PlaybackStatsRepository
import moe.ouom.neriplayer.data.traffic.TrafficStatsRepository
import moe.ouom.neriplayer.wear.MainActivity
import okhttp3.OkHttpClient

internal fun installWearPlayerDependencies(application: Application) {
    PlayerDependencies.install(
        PlayerEnvironment(
            application = application,
            repositories = WearRepositoryDependencies,
            downloads = WearPlayerDownloads,
            listenTogether = WearPlayerListenTogether,
            presentation = WearPlayerPresentation,
            isReady = WearContainer::isInitialized,
            launchBackgroundIo = WearContainer::launchBackgroundIo
        )
    )
}

private object WearRepositoryDependencies : PlayerRepositoryDependencies {
    override val settingsRepo: SettingsRepository get() = WearContainer.settingsRepo
    override val biliCookieRepo: BiliCookieRepository get() = WearContainer.biliCookieRepo
    override val neteaseCookieRepo: NeteaseCookieRepository get() = WearContainer.neteaseCookieRepo
    override val youtubeAuthRepo: YouTubeAuthRepository get() = WearContainer.youtubeAuthRepo
    override val biliClient: BiliClient get() = WearContainer.biliClient
    override val neteaseClient: NeteaseClient get() = WearContainer.neteaseClient
    override val youtubeMusicClient: YouTubeMusicClient get() = WearContainer.youtubeMusicClient
    override val biliPlaybackRepository: BiliPlaybackRepository get() = WearContainer.biliPlaybackRepository
    override val youtubeMusicPlaybackRepository: YouTubeMusicPlaybackRepository
        get() = WearContainer.youtubeMusicPlaybackRepository
    override val biliSponsorBlockRepository: BiliSponsorBlockRepository
        get() = WearContainer.biliSponsorBlockRepository
    override val biliVideoSkipRepository: BiliVideoSkipRepository
        get() = WearContainer.biliVideoSkipRepository
    override val cloudMusicSearchApi: CloudMusicSearchApi get() = WearContainer.cloudMusicSearchApi
    override val qqMusicSearchApi: QQMusicLyricsRepository get() = WearContainer.qqMusicSearchApi
    override val lrcLibClient: LrcLibLyricsRepository get() = WearContainer.lrcLibClient
    override val amllTtmlClient: AmllLyricsRepository get() = WearContainer.amllTtmlClient
    override val editableLyricsMatcher: EditableLyricsMatcher get() = WearContainer.editableLyricsMatcher
    override val playHistoryRepo: PlayHistoryRepository get() = WearContainer.playHistoryRepo
    override val playlistUsageRepo: PlaylistUsageRepository get() = WearContainer.playlistUsageRepo
    override val playbackStatsRepo: PlaybackStatsRepository get() = WearContainer.playbackStatsRepo
    override val localPlaylistPlaybackStatsRepo: LocalPlaylistPlaybackStatsRepository
        get() = WearContainer.localPlaylistPlaybackStatsRepo
    override val trafficStatsRepo: TrafficStatsRepository get() = WearContainer.trafficStatsRepo
    override val sharedOkHttpClient: OkHttpClient get() = WearContainer.sharedOkHttpClient
}

/** 第一阶段手表端不做离线下载与本地文件播放：下载存在性一律为空。 */
private object WearPlayerDownloads : PlayerDownloadAccess {
    override val downloadPresenceVersion: StateFlow<Int> = MutableStateFlow(0)

    override fun downloadedSongs(): List<SongItem> = emptyList()
    override fun hasDownloadedSongCached(song: SongItem): Boolean = false
    override fun findDownloadedSongCached(song: SongItem): PlayerDownloadedArtwork? = null
    override fun isLikelyManagedDownloadSongFast(context: Context, song: SongItem): Boolean = false
    override fun scanLocalFiles(context: Context, forceRefresh: Boolean) = Unit
    override fun getLocalPlaybackUri(context: Context, song: SongItem): String? = null

    override suspend fun resolvePermittedLocalPlaybackUri(
        context: Context,
        song: SongItem,
        rawLocalReference: String?,
        sourceContext: ResolvedLocalMediaSource?
    ): String? = null

    override suspend fun resolvePermittedLocalPlayback(
        context: Context,
        song: SongItem,
        rawLocalReference: String?,
        sourceContext: ResolvedLocalMediaSource?
    ): PlayerLocalPlaybackResolution = PlayerLocalPlaybackResolution.NotIndexed

    override fun resolveIndexedLocalPlaybackReference(
        context: Context,
        song: SongItem
    ): PlayerLocalPlaybackResolution = PlayerLocalPlaybackResolution.NotIndexed

    override fun hasRecentlyCompletedAudio(song: SongItem): Boolean = false
    override fun invalidateCompletedAudioReference(song: SongItem) = Unit
    override fun isSongDownloadActive(songKey: String): Boolean = false
    override fun isMissingReferenceFailure(error: Throwable): Boolean = false
    override fun peekLocalCoverUri(song: SongItem): String? = null

    override suspend fun findCoverReferenceByFileName(
        context: Context,
        fileName: String,
        forceRefresh: Boolean,
        preferSidecarRefresh: Boolean
    ): String? = null

    override fun getLyricsBundleFast(
        context: Context,
        song: SongItem,
        allowColdSafProbe: Boolean
    ): PlayerDownloadedLyrics = PlayerDownloadedLyrics(
        lyric = null,
        translatedLyric = null,
        romanizedLyric = null,
        hasOriginalSidecar = false,
        hasTranslatedSidecar = false,
        hasRomanizedSidecar = false
    )

    override fun getLyricContent(context: Context, song: SongItem): String? = null
    override fun getTranslatedLyricContent(context: Context, song: SongItem): String? = null
    override fun getRomanizedLyricContent(context: Context, song: SongItem): String? = null

    override suspend fun syncDownloadedSongMetadataNow(
        song: SongItem,
        clearRestorableOverrides: PlayerMetadataClearRequest
    ): PlayerDownloadedMetadataSyncOutcome = PlayerDownloadedMetadataSyncOutcome.NOT_DOWNLOADED

    override fun syncDownloadedSongMetadata(
        song: SongItem,
        clearRestorableOverrides: PlayerMetadataClearRequest
    ) = Unit
}

/** 第一阶段不支持一起听：不对接房间与同步，保持在房间外状态。 */
private object WearPlayerListenTogether : PlayerListenTogetherAccess {
    override val roomState: StateFlow<ListenTogetherRoomState?> = MutableStateFlow(null)
    override val sessionState: StateFlow<ListenTogetherSessionState> =
        MutableStateFlow(ListenTogetherSessionState())

    override fun resumeListenerAfterSafetyPause() = Unit
    override fun isControllerAudioLinkUnavailable(roomId: String, stableKey: String): Boolean = false
}

private object WearPlayerPresentation : PlayerPresentationHost {
    override fun mainActivityIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }

    override fun shouldEnterSafeMode(context: Context): Boolean = false
    override fun shouldProcessUsbAttachedAction(action: String?, handlingEnabled: Boolean): Boolean = false
    override fun backgroundBehaviorAllowance(context: Context): BackgroundBehaviorAllowance =
        BackgroundBehaviorAllowance(
            ignoringBatteryOptimizations = false,
            backgroundAppOpsAllowed = true
        )

    override fun showFeedback(context: Context, message: String, forceToast: Boolean) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
        }
    }

    override fun hasInstalledWidgets(context: Context): Boolean = false
    override fun publishWidget(context: Context, state: PlaybackWidgetState, artwork: Bitmap?) = Unit
    override fun publishWidgetProgress(context: Context, state: PlaybackWidgetState) = Unit

    override suspend fun loadArtwork(context: Context, source: String, sizePx: Int): Bitmap? {
        val request = ImageRequest.Builder(context)
            .data(source)
            .size(sizePx)
            .allowHardware(false)
            .build()
        val drawable = Coil.imageLoader(context).execute(request).drawable ?: return null
        return drawable.toBitmap()
    }
}
