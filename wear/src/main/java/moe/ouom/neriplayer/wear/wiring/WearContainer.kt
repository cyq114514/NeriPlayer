package moe.ouom.neriplayer.wear.wiring

import android.app.Application
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import moe.ouom.neriplayer.common.logging.NPLogger
import moe.ouom.neriplayer.core.player.PlayerManager
import moe.ouom.neriplayer.data.auth.youtube.YouTubeRotationHost
import moe.ouom.neriplayer.data.auth.youtube.YouTubeRotationHosts
import moe.ouom.neriplayer.data.history.PlayHistoryRepository
import moe.ouom.neriplayer.data.local.database.maintenance.LegacyJsonCleanupRequests
import moe.ouom.neriplayer.data.local.media.source.CrashLogCleanup
import moe.ouom.neriplayer.data.local.media.source.LocalMediaHostAccess
import moe.ouom.neriplayer.data.local.platform.bilibili.BiliVideoSkipRepositoryProvider
import moe.ouom.neriplayer.data.local.playlist.LocalPlaylistRepository
import moe.ouom.neriplayer.data.model.youtube.auth.YOUTUBE_MUSIC_ORIGIN
import moe.ouom.neriplayer.data.network.DataHttpClients
import moe.ouom.neriplayer.data.playlist.usage.LocalPlaylistPlaybackStatsRepository
import moe.ouom.neriplayer.data.playlist.usage.PlaylistUsageRepository
import moe.ouom.neriplayer.data.settings.SettingsRepository
import moe.ouom.neriplayer.data.stats.PlaybackStatsRepository
import moe.ouom.neriplayer.data.sync.host.SyncPlaybackActivity
import moe.ouom.neriplayer.data.traffic.TrafficStatsRepository
import moe.ouom.neriplayer.network.http.RedirectTargetReuseInterceptor
import moe.ouom.neriplayer.network.http.logHttpDiagnostics
import moe.ouom.neriplayer.network.proxy.DynamicProxySelector
import moe.ouom.neriplayer.network.proxy.NetworkDns
import moe.ouom.neriplayer.network.weblogin.WebViewNetworkRoute
import moe.ouom.neriplayer.platform.bilibili.api.client.BiliClient
import moe.ouom.neriplayer.platform.bilibili.api.stream.BiliStreamCredentialInterceptor
import moe.ouom.neriplayer.platform.bilibili.auth.BiliCookieRepository
import moe.ouom.neriplayer.platform.bilibili.playback.BiliClientAudioDataSource
import moe.ouom.neriplayer.platform.bilibili.playback.BiliPlaybackRepository
import moe.ouom.neriplayer.platform.bilibili.skip.sponsorblock.BiliSponsorBlockRepository
import moe.ouom.neriplayer.platform.lyrics.api.client.AmllTtmlClient
import moe.ouom.neriplayer.platform.lyrics.api.client.KugouLyricsClient
import moe.ouom.neriplayer.platform.lyrics.api.client.LrcLibClient
import moe.ouom.neriplayer.platform.lyrics.repository.AmllLyricsRepository
import moe.ouom.neriplayer.platform.lyrics.repository.EditableLyricsMatcher
import moe.ouom.neriplayer.platform.lyrics.repository.KugouLyricsRepository
import moe.ouom.neriplayer.platform.lyrics.repository.LrcLibLyricsRepository
import moe.ouom.neriplayer.platform.lyrics.repository.QQMusicLyricsRepository
import moe.ouom.neriplayer.platform.netease.api.auth.NeteaseYdDeviceTokenProvider
import moe.ouom.neriplayer.platform.netease.api.client.NeteaseClient
import moe.ouom.neriplayer.platform.netease.auth.NeteaseCookieRepository
import moe.ouom.neriplayer.platform.search.api.client.CloudMusicSearchApi
import moe.ouom.neriplayer.platform.search.api.client.QQMusicSearchApi
import moe.ouom.neriplayer.platform.youtube.api.bootstrap.YouTubePlaybackBootstrapCoordinator
import moe.ouom.neriplayer.platform.youtube.api.client.YouTubeMusicClient
import moe.ouom.neriplayer.platform.youtube.api.protocol.YouTubeCatalogSource
import moe.ouom.neriplayer.platform.youtube.api.transport.buildYouTubeInnertubeRequestHeaders
import moe.ouom.neriplayer.platform.youtube.api.transport.buildYouTubePageRequestHeaders
import moe.ouom.neriplayer.platform.youtube.api.transport.buildYouTubeStreamRequestHeaders
import moe.ouom.neriplayer.platform.youtube.api.transport.isTrustedYouTubeHost
import moe.ouom.neriplayer.platform.youtube.api.transport.isYouTubeGoogleVideoHost
import moe.ouom.neriplayer.platform.youtube.api.transport.isYouTubeInnertubeHost
import moe.ouom.neriplayer.platform.youtube.api.transport.range.YouTubeGoogleVideoRangeSupport
import moe.ouom.neriplayer.platform.youtube.api.transport.shouldApplyYouTubeRequestAuth
import moe.ouom.neriplayer.platform.youtube.auth.YouTubeAuthAutoRefreshManager
import moe.ouom.neriplayer.platform.youtube.auth.YouTubeAuthRepository
import moe.ouom.neriplayer.platform.youtube.auth.mergeYouTubeAuthCookieUpdates
import moe.ouom.neriplayer.platform.youtube.config.YouTubeFeatureDisabledException
import moe.ouom.neriplayer.platform.youtube.config.YouTubeFeatureGate
import moe.ouom.neriplayer.platform.youtube.repository.YouTubeMusicPlaybackRepository
import moe.ouom.neriplayer.platform.youtube.settings.YouTubeContentSettings
import moe.ouom.neriplayer.wear.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 手表端最小依赖容器。
 *
 * 上游的 AppContainer 位于 :app 手机端模块，无法被独立的手表应用模块复用。
 * 这里只组装播放与搜索必需的仓储/客户端，以及各业务模块要求的宿主绑定，
 * 不引入下载队列、同步任务、悬浮窗等第一阶段范围外的能力。
 */
object WearContainer {
    private lateinit var application: Application
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @Volatile
    private var initialized = false

    val applicationContext: Application
        get() = application

    fun isInitialized(): Boolean = initialized

    val settingsRepo by lazy { SettingsRepository(application) }
    val neteaseCookieRepo by lazy { NeteaseCookieRepository(application) }
    val biliCookieRepo by lazy { BiliCookieRepository(application) }
    val youtubeAuthRepo by lazy { YouTubeAuthRepository(application) }

    internal val youtubeAuthAutoRefreshManager by lazy {
        YouTubeAuthAutoRefreshManager(
            httpClientProvider = { sharedOkHttpClient },
            context = application,
            authStore = youtubeAuthRepo,
            awaitWebViewRoute = { context -> WebViewNetworkRoute.awaitBackgroundAuthRoute(context) }
        )
    }

    private val youtubePlaybackBootstrapCoordinator = YouTubePlaybackBootstrapCoordinator()

    val sharedOkHttpClient by lazy {
        val clientBuilder = OkHttpClient.Builder()
            .logHttpDiagnostics("wear-shared")
            .dns(NetworkDns)
            .proxySelector(DynamicProxySelector)
            .addInterceptor { chain ->
                val request = chain.request()
                val host = request.url.host.lowercase()
                if (!isTrustedYouTubeHost(host)) {
                    return@addInterceptor chain.proceed(request)
                }
                if (!YouTubeFeatureGate.isEnabled()) {
                    throw YouTubeFeatureDisabledException()
                }
                if (!shouldApplyYouTubeRequestAuth(host)) {
                    return@addInterceptor chain.proceed(request)
                }
                val authSnapshot = youtubeAuthRepo.captureAuthSnapshot()
                val auth = authSnapshot.auth
                val originalHeaders = linkedMapOf<String, String>().apply {
                    request.headers.names().forEach { name ->
                        request.header(name)?.let { value -> put(name, value) }
                    }
                }
                val resolvedHeaders = when {
                    isYouTubeGoogleVideoHost(host) -> auth.buildYouTubeStreamRequestHeaders(
                        original = originalHeaders,
                        refererOrigin = request.header("Referer")
                            .orEmpty()
                            .removeSuffix("/")
                            .ifBlank {
                                request.header("Origin").orEmpty().removeSuffix("/")
                            }
                            .ifBlank { auth.origin.ifBlank { YOUTUBE_MUSIC_ORIGIN } },
                        streamUrl = request.url.toString()
                    )

                    isYouTubeInnertubeRequest(request) -> auth.buildYouTubeInnertubeRequestHeaders(
                        original = originalHeaders,
                        authorizationOrigin = auth.origin.ifBlank { YOUTUBE_MUSIC_ORIGIN },
                        includeAuthorization = true
                    )

                    else -> auth.buildYouTubePageRequestHeaders(original = originalHeaders)
                }
                val builder = request.newBuilder()
                request.headers.names().forEach { name -> builder.removeHeader(name) }
                resolvedHeaders.forEach { (name, value) -> builder.header(name, value) }
                val response = chain.proceed(builder.build())
                val setCookieHeaders = response.headers.values("Set-Cookie")
                if (setCookieHeaders.isNotEmpty()) {
                    runCatching {
                        youtubeAuthRepo.updateAuthIfCurrent(authSnapshot) { current ->
                            mergeYouTubeAuthCookieUpdates(
                                base = current,
                                setCookieHeaders = setCookieHeaders
                            )
                        }
                    }.onFailure { error ->
                        NPLogger.w("WearContainer", "Failed to merge YouTube Set-Cookie headers", error)
                    }
                }
                response
            }
            // 放在鉴权之后：请求头仍按原直链生成，只把分块请求改发到已知的跳转目标
            .addInterceptor(
                RedirectTargetReuseInterceptor(
                    shouldReuse = { url -> YouTubeGoogleVideoRangeSupport.shouldUseChunkedRange(url.toString()) }
                )
            )
            .addNetworkInterceptor(BiliStreamCredentialInterceptor())
        configureSharedOkHttpClient(clientBuilder).build()
    }

    val neteaseClient by lazy {
        NeteaseClient {
            NeteaseYdDeviceTokenProvider(applicationContext).getCommentToken()
        }.also { client ->
            neteaseCookieRepo.withCurrentCookies { cookies -> client.setPersistedCookies(cookies) }
        }
    }

    val biliClient by lazy { BiliClient(biliCookieRepo, client = sharedOkHttpClient) }

    val biliPlaybackRepository by lazy {
        val dataSource = BiliClientAudioDataSource(biliClient)
        BiliPlaybackRepository(dataSource) { settingsRepo.biliAudioQualityFlow.first() }
    }

    val youtubeMusicClient by lazy {
        YouTubeMusicClient(
            authRepo = youtubeAuthRepo,
            okHttpClient = sharedOkHttpClient,
            authAutoRefreshManager = youtubeAuthAutoRefreshManager
        )
    }

    val youtubeMusicPlaybackRepository by lazy {
        YouTubeMusicPlaybackRepository(
            okHttpClient = sharedOkHttpClient,
            audioQualityProvider = { settingsRepo.youtubeAudioQualityFlow.first() },
            playbackSourceProvider = { settingsRepo.youtubePlaybackSourceFlow.first() },
            authProvider = youtubeAuthRepo::getAuthOnce,
            authAutoRefreshManager = youtubeAuthAutoRefreshManager,
            applicationContext = application,
            bootstrapCoordinator = youtubePlaybackBootstrapCoordinator
        )
    }

    val youtubeMusicDownloadPlaybackRepository by lazy {
        YouTubeMusicPlaybackRepository(
            okHttpClient = sharedOkHttpClient.newBuilder()
                .logHttpDiagnostics("wear-youtube-download")
                .callTimeout(YOUTUBE_DOWNLOAD_PLAYBACK_CALL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .build(),
            audioQualityProvider = { settingsRepo.youtubeAudioQualityFlow.first() },
            playbackSourceProvider = { settingsRepo.youtubePlaybackSourceFlow.first() },
            authProvider = youtubeAuthRepo::getAuthOnce,
            authAutoRefreshManager = youtubeAuthAutoRefreshManager,
            applicationContext = application,
            bootstrapCoordinator = youtubePlaybackBootstrapCoordinator
        )
    }

    val biliSponsorBlockRepository by lazy { BiliSponsorBlockRepository(sharedOkHttpClient) }
    val biliVideoSkipRepository by lazy { BiliVideoSkipRepositoryProvider.getInstance(application) }

    val cloudMusicSearchApi by lazy {
        CloudMusicSearchApi(neteaseClient, sharedOkHttpClient, debugLogging = BuildConfig.DEBUG)
    }
    val amllTtmlClient by lazy { AmllLyricsRepository(AmllTtmlClient(sharedOkHttpClient)) }
    val lrcLibClient by lazy { LrcLibLyricsRepository(LrcLibClient(sharedOkHttpClient)) }
    val kugouLyricsClient by lazy { KugouLyricsRepository(KugouLyricsClient(sharedOkHttpClient)) }
    val qqMusicSearchApi by lazy {
        QQMusicLyricsRepository(
            api = QQMusicSearchApi(sharedOkHttpClient, debugLogging = BuildConfig.DEBUG),
            amllTtmlClient = amllTtmlClient,
            amllLyricsEnabledProvider = { settingsRepo.amllLyricsEnabledFlow.first() }
        )
    }
    val editableLyricsMatcher by lazy {
        EditableLyricsMatcher(
            cloudMusicSearchApi = cloudMusicSearchApi,
            qqMusicSearchApi = qqMusicSearchApi,
            kugouLyricsClient = kugouLyricsClient,
            lrcLibClient = lrcLibClient,
            amllTtmlClient = amllTtmlClient,
            youtubeMusicClient = youtubeMusicClient
        )
    }

    val playHistoryRepo by lazy { PlayHistoryRepository.getInstance(application) }
    val playlistUsageRepo by lazy { PlaylistUsageRepository.getInstance(application) }
    val playbackStatsRepo by lazy { PlaybackStatsRepository.getInstance(application) }
    val localPlaylistPlaybackStatsRepo by lazy {
        LocalPlaylistPlaybackStatsRepository.getInstance(application)
    }
    val trafficStatsRepo by lazy { TrafficStatsRepository.getInstance(application) }
    val localPlaylistRepository by lazy { LocalPlaylistRepository.getInstance(application) }

    fun launchBackgroundIo(block: suspend CoroutineScope.() -> Unit): Job = scope.launch(block = block)

    fun initialize(app: Application) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            application = app
            YouTubeContentSettings.initialize(app)
            YouTubeCatalogSource.bind(
                policy = { YouTubeContentSettings.preferences.value },
                systemLocale = YouTubeContentSettings::systemLocale
            )
            bindHostAccess(app)
            initialized = true
            installWearPlayerDependencies(app)
            PlayerManager.bindApplication(app)
        }
    }

    private fun bindHostAccess(app: Application) {
        // 第一阶段不做下载与旧 JSON 清理：调度请求直接忽略
        LegacyJsonCleanupRequests.bind { _, _ -> }
        LocalMediaHostAccess.bind(
            downloads = WearLocalMediaDownloads(),
            covers = WearLocalMediaCovers,
            crashLogs = CrashLogCleanup { false }
        )
        DataHttpClients.bind { sharedOkHttpClient }
        SyncPlaybackActivity.bind { PlayerManager.playbackControlPlayingFlow.value }
        YouTubeRotationHosts.bind(object : YouTubeRotationHost {
            override fun isInitialized(): Boolean = WearContainer.isInitialized()
            override suspend fun isYouTubeEnabled(): Boolean = settingsRepo.youtubeEnabledFlow.first()
            override val authStore get() = youtubeAuthRepo
        })
    }

    private fun isYouTubeInnertubeRequest(request: Request): Boolean {
        val host = request.url.host.lowercase()
        val path = request.url.encodedPath.lowercase()
        return isYouTubeInnertubeHost(host) || path.startsWith("/youtubei/")
    }

    private fun configureSharedOkHttpClient(builder: OkHttpClient.Builder): OkHttpClient.Builder {
        return builder
            .connectTimeout(SHARED_HTTP_CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(SHARED_HTTP_READ_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .callTimeout(0L, TimeUnit.MILLISECONDS)
            .connectionPool(okhttp3.ConnectionPool(8, 5L, TimeUnit.MINUTES))
            .retryOnConnectionFailure(true)
    }

    private const val SHARED_HTTP_CONNECT_TIMEOUT_MS = 8_000L
    private const val SHARED_HTTP_READ_TIMEOUT_MS = 20_000L
    private const val YOUTUBE_DOWNLOAD_PLAYBACK_CALL_TIMEOUT_MS = 20_000L
}
