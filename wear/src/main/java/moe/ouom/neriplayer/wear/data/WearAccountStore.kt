package moe.ouom.neriplayer.wear.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.ouom.neriplayer.common.logging.NPLogger
import moe.ouom.neriplayer.data.model.SongItem
import moe.ouom.neriplayer.data.model.netease.auth.NeteaseQrLoginChannel
import moe.ouom.neriplayer.platform.bilibili.api.auth.BiliQrLoginClient
import moe.ouom.neriplayer.platform.netease.api.auth.NeteaseQrLoginClient
import moe.ouom.neriplayer.wear.wiring.WearContainer

enum class WearQrStatus {
    IDLE,
    LOADING,
    WAITING_SCAN,
    SCANNED_CONFIRM,
    EXPIRED,
    CONFIRMED,
    ERROR
}

data class WearQrUiState(
    val platform: WearCloudPlatform? = null,
    val status: WearQrStatus = WearQrStatus.IDLE,
    val qrContent: String? = null,
    val message: String = ""
)

data class WearAccountUiState(
    val neteaseLoggedIn: Boolean = false,
    val biliLoggedIn: Boolean = false,
    val neteasePlaylists: List<WearCloudPlaylistSummary> = emptyList(),
    val biliPlaylists: List<WearCloudPlaylistSummary> = emptyList(),
    val neteaseLoading: Boolean = false,
    val biliLoading: Boolean = false,
    val neteaseError: String? = null,
    val biliError: String? = null
)

/**
 * 手表端账号与云端歌单管理：
 * - 复用上游 NeteaseQrLoginClient / BiliQrLoginClient 完成二维码扫码登录
 * - 登录态直接写入上游加密 CookieRepository，与播放器音源鉴权打通
 * - 拉取网易云个人歌单与 B 站收藏夹，并在手表端直接点播
 */
object WearAccountStore {
    private const val TAG = "WearAccount"
    private const val POLL_INTERVAL_MS = 2_000L
    private const val NETEASE_TRACK_FETCH_LIMIT = 150

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _accountState = MutableStateFlow(WearAccountUiState())
    val accountState: StateFlow<WearAccountUiState> = _accountState.asStateFlow()

    private val _qrState = MutableStateFlow(WearQrUiState())
    val qrState: StateFlow<WearQrUiState> = _qrState.asStateFlow()

    private var observingAuth = false
    private var qrJob: Job? = null
    private var neteaseRefreshJob: Job? = null
    private var biliRefreshJob: Job? = null

    fun ensureObserving() {
        if (observingAuth) return
        observingAuth = true
        syncLoginFlags()

        scope.launch {
            WearContainer.neteaseCookieRepo.cookieFlow.collect { cookies ->
                val loggedIn = !cookies["MUSIC_U"].isNullOrBlank()
                _accountState.update { it.copy(neteaseLoggedIn = loggedIn) }
                if (loggedIn) {
                    WearContainer.neteaseClient.setPersistedCookies(cookies)
                    refreshNeteasePlaylists()
                } else {
                    neteaseRefreshJob?.cancel()
                    _accountState.update {
                        it.copy(
                            neteasePlaylists = emptyList(),
                            neteaseLoading = false,
                            neteaseError = null
                        )
                    }
                }
            }
        }

        scope.launch {
            WearContainer.biliCookieRepo.cookieFlow.collect { cookies ->
                val loggedIn = !cookies["SESSDATA"].isNullOrBlank()
                _accountState.update { it.copy(biliLoggedIn = loggedIn) }
                if (loggedIn) {
                    refreshBiliPlaylists()
                } else {
                    biliRefreshJob?.cancel()
                    _accountState.update {
                        it.copy(
                            biliPlaylists = emptyList(),
                            biliLoading = false,
                            biliError = null
                        )
                    }
                }
            }
        }
    }

    private fun syncLoginFlags() {
        val neteaseLoggedIn = !WearContainer.neteaseCookieRepo.getCookiesOnce()["MUSIC_U"].isNullOrBlank()
        val biliLoggedIn = !WearContainer.biliCookieRepo.getCookiesOnce()["SESSDATA"].isNullOrBlank()
        _accountState.update {
            it.copy(
                neteaseLoggedIn = neteaseLoggedIn,
                biliLoggedIn = biliLoggedIn
            )
        }
    }

    fun startQrLogin(context: Context, platform: WearCloudPlatform) {
        cancelQrLogin()
        val appContext = context.applicationContext
        _qrState.value = WearQrUiState(
            platform = platform,
            status = WearQrStatus.LOADING,
            qrContent = null,
            message = "正在生成二维码…"
        )
        qrJob = scope.launch {
            when (platform) {
                WearCloudPlatform.BILIBILI -> runBiliQrLogin()
                WearCloudPlatform.NETEASE -> runNeteaseQrLogin(appContext)
            }
        }
    }

    fun cancelQrLogin() {
        qrJob?.cancel()
        qrJob = null
        _qrState.value = WearQrUiState()
    }

    private suspend fun runBiliQrLogin() {
        val client = BiliQrLoginClient()
        try {
            val session = withContext(Dispatchers.IO) { client.createSession() }
            _qrState.value = WearQrUiState(
                platform = WearCloudPlatform.BILIBILI,
                status = WearQrStatus.WAITING_SCAN,
                qrContent = session.qrContent,
                message = "请用 B站 App 扫码"
            )
            while (scope.isActive) {
                delay(POLL_INTERVAL_MS)
                val result = withContext(Dispatchers.IO) { client.checkLogin(session) }
                when {
                    result.isConfirmed -> {
                        withContext(Dispatchers.IO) {
                            WearContainer.biliCookieRepo.saveCookies(result.cookies)
                        }
                        _qrState.value = WearQrUiState(
                            platform = WearCloudPlatform.BILIBILI,
                            status = WearQrStatus.CONFIRMED,
                            qrContent = null,
                            message = "B站登录成功"
                        )
                        return
                    }

                    result.code == 86090 -> {
                        _qrState.update {
                            it.copy(
                                status = WearQrStatus.SCANNED_CONFIRM,
                                message = "已扫码，请在手机确认"
                            )
                        }
                    }

                    result.code == 86038 -> {
                        _qrState.update {
                            it.copy(
                                status = WearQrStatus.EXPIRED,
                                message = "二维码已过期，点击刷新"
                            )
                        }
                        return
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            NPLogger.w(TAG, "B站扫码登录失败", e)
            _qrState.value = WearQrUiState(
                platform = WearCloudPlatform.BILIBILI,
                status = WearQrStatus.ERROR,
                qrContent = null,
                message = e.message?.takeIf { it.isNotBlank() } ?: "获取二维码失败"
            )
        } finally {
            client.reset()
        }
    }

    private suspend fun runNeteaseQrLogin(appContext: Context) {
        val client = NeteaseQrLoginClient(appContext)
        try {
            // 手表端优先使用 APP 通道，避免依赖 WebView 易盾设备令牌导致长时间等待
            val session = withContext(Dispatchers.IO) {
                client.createSession(preferred = NeteaseQrLoginChannel.APP)
            }
            _qrState.value = WearQrUiState(
                platform = WearCloudPlatform.NETEASE,
                status = WearQrStatus.WAITING_SCAN,
                qrContent = session.qrContent,
                message = "请用网易云音乐扫码"
            )
            while (scope.isActive) {
                delay(POLL_INTERVAL_MS)
                val result = withContext(Dispatchers.IO) { client.checkLogin(session) }
                when {
                    result.isConfirmed -> {
                        val saved = withContext(Dispatchers.IO) {
                            val ok = WearContainer.neteaseCookieRepo.saveCookies(result.cookies)
                            if (ok) {
                                WearContainer.neteaseClient.setPersistedCookies(
                                    WearContainer.neteaseCookieRepo.getCookiesOnce()
                                )
                            }
                            ok
                        }
                        if (!saved) {
                            _qrState.value = WearQrUiState(
                                platform = WearCloudPlatform.NETEASE,
                                status = WearQrStatus.ERROR,
                                qrContent = null,
                                message = "登录凭据保存失败"
                            )
                            return
                        }
                        _qrState.value = WearQrUiState(
                            platform = WearCloudPlatform.NETEASE,
                            status = WearQrStatus.CONFIRMED,
                            qrContent = null,
                            message = "网易云登录成功"
                        )
                        return
                    }

                    result.code == 802 -> {
                        _qrState.update {
                            it.copy(
                                status = WearQrStatus.SCANNED_CONFIRM,
                                message = "已扫码，请在手机确认"
                            )
                        }
                    }

                    result.code == 800 -> {
                        _qrState.update {
                            it.copy(
                                status = WearQrStatus.EXPIRED,
                                message = "二维码已过期，点击刷新"
                            )
                        }
                        return
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            NPLogger.w(TAG, "网易云扫码登录失败", e)
            _qrState.value = WearQrUiState(
                platform = WearCloudPlatform.NETEASE,
                status = WearQrStatus.ERROR,
                qrContent = null,
                message = e.message?.takeIf { it.isNotBlank() } ?: "获取二维码失败"
            )
        } finally {
            client.reset()
        }
    }

    fun logout(platform: WearCloudPlatform) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                when (platform) {
                    WearCloudPlatform.NETEASE -> {
                        WearContainer.neteaseCookieRepo.clear()
                        WearContainer.neteaseClient.logout()
                    }

                    WearCloudPlatform.BILIBILI -> {
                        WearContainer.biliCookieRepo.clear()
                    }
                }
            }.onFailure { error ->
                NPLogger.w(TAG, "退出登录失败 platform=$platform", error)
            }
        }
    }

    fun refreshNeteasePlaylists() {
        if (!_accountState.value.neteaseLoggedIn) return
        neteaseRefreshJob?.cancel()
        neteaseRefreshJob = scope.launch {
            _accountState.update { it.copy(neteaseLoading = true, neteaseError = null) }
            try {
                val playlists = withContext(Dispatchers.IO) {
                    val userId = WearContainer.neteaseClient.getCurrentUserId()
                    val raw = WearContainer.neteaseClient.getUserPlaylists(userId, offset = 0, limit = 50)
                    parseWearNeteaseUserPlaylists(raw)
                }
                _accountState.update {
                    it.copy(
                        neteasePlaylists = playlists,
                        neteaseLoading = false,
                        neteaseError = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                NPLogger.w(TAG, "拉取网易云歌单失败", e)
                _accountState.update {
                    it.copy(
                        neteaseLoading = false,
                        neteaseError = e.message?.takeIf { it.isNotBlank() } ?: "拉取网易云歌单失败"
                    )
                }
            }
        }
    }

    fun refreshBiliPlaylists() {
        if (!_accountState.value.biliLoggedIn) return
        biliRefreshJob?.cancel()
        biliRefreshJob = scope.launch {
            _accountState.update { it.copy(biliLoading = true, biliError = null) }
            try {
                val playlists = withContext(Dispatchers.IO) {
                    val mid = WearContainer.biliClient.loginAccountMid()
                        ?: error("未能获取 B站账号信息，请重新登录")
                    val created = WearContainer.biliClient.getUserCreatedFavFolders(mid)
                    val collected = runCatching {
                        WearContainer.biliClient.getUserCollectedFavFolders(mid)
                    }.getOrDefault(emptyList())
                    (created + collected)
                        .filter { it.state == 0 && it.mediaId != 0L }
                        .distinctBy { it.mediaId }
                        .mapNotNull { it.toWearCloudPlaylistSummary() }
                }
                _accountState.update {
                    it.copy(
                        biliPlaylists = playlists,
                        biliLoading = false,
                        biliError = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                NPLogger.w(TAG, "拉取 B站收藏夹失败", e)
                _accountState.update {
                    it.copy(
                        biliLoading = false,
                        biliError = e.message?.takeIf { it.isNotBlank() } ?: "拉取 B站收藏夹失败"
                    )
                }
            }
        }
    }

    suspend fun loadCloudPlaylistSongs(
        platform: WearCloudPlatform,
        playlistId: Long
    ): Pair<String?, List<SongItem>> = withContext(Dispatchers.IO) {
        when (platform) {
            WearCloudPlatform.NETEASE -> {
                val raw = WearContainer.neteaseClient.getPlaylistDetailCancellable(playlistId)
                val parsed = parseWearNeteasePlaylistDetail(raw)
                val existingById = parsed.tracks.associateBy { it.id }
                val targetIds = parsed.trackIds.take(NETEASE_TRACK_FETCH_LIMIT)
                val missingIds = targetIds.filterNot { existingById.containsKey(it) }
                val songs = if (missingIds.isNotEmpty()) {
                    val fetched = parseWearNeteaseSongsDetail(
                        WearContainer.neteaseClient.getSongDetailCancellable(missingIds)
                    ).associateBy { it.id }
                    val merged = existingById + fetched
                    targetIds.mapNotNull { merged[it] }
                } else {
                    parsed.tracks
                }
                parsed.name.takeIf { it.isNotBlank() } to songs
            }

            WearCloudPlatform.BILIBILI -> {
                val info = runCatching {
                    WearContainer.biliClient.getFavFolderInfo(playlistId)
                }.getOrNull()
                val items = WearContainer.biliClient.getAllFavFolderItems(playlistId)
                val songs = items.mapNotNull { it.toWearSongItemOrNull() }
                info?.title?.takeIf { it.isNotBlank() } to songs
            }
        }
    }
}
