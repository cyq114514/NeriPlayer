package moe.ouom.neriplayer.wear.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.ouom.neriplayer.common.logging.NPLogger
import moe.ouom.neriplayer.data.model.SongItem
import moe.ouom.neriplayer.wear.wiring.WearContainer

enum class WearSearchSource(val label: String) {
    BILIBILI("B站"),
    NETEASE("网易云")
}

data class WearSearchUiState(
    val query: String = "",
    val source: WearSearchSource = WearSearchSource.BILIBILI,
    val loading: Boolean = false,
    val searched: Boolean = false,
    val results: List<SongItem> = emptyList(),
    val errorMessage: String? = null
)

/**
 * 搜索页状态：放在进程级单例中，返回播放页后再次进入搜索仍能保留关键词与结果。
 * 两个音源都复用上游接口：B 站走 BiliClient.searchMusicVideos（无需登录），网易云走 CloudMusicSearchApi。
 */
object WearSearchStore {
    private const val TAG = "WearSearch"

    private val _state = MutableStateFlow(WearSearchUiState())
    val state: StateFlow<WearSearchUiState> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var searchJob: Job? = null
    private var activeRequestId = 0L

    fun updateQuery(value: String) {
        _state.update { it.copy(query = value, errorMessage = null) }
    }

    fun toggleSource() {
        searchJob?.cancel()
        activeRequestId++
        _state.update {
            val next = if (it.source == WearSearchSource.BILIBILI) WearSearchSource.NETEASE else WearSearchSource.BILIBILI
            it.copy(
                source = next,
                loading = false,
                searched = false,
                results = emptyList(),
                errorMessage = null
            )
        }
    }

    fun submit() {
        val keyword = _state.value.query.trim()
        if (keyword.isEmpty()) {
            searchJob?.cancel()
            activeRequestId++
            _state.update {
                it.copy(loading = false, searched = false, results = emptyList(), errorMessage = null)
            }
            return
        }
        searchJob?.cancel()
        val requestId = ++activeRequestId
        val source = _state.value.source
        _state.update {
            it.copy(loading = true, searched = true, results = emptyList(), errorMessage = null)
        }
        searchJob = scope.launch {
            try {
                val songs = withContext(Dispatchers.IO) {
                    when (source) {
                        WearSearchSource.BILIBILI -> WearContainer.biliClient
                            .searchMusicVideos(keyword, 1)
                            .items
                            .distinctBy { it.aid }
                            .map { it.toWearSongItem() }

                        WearSearchSource.NETEASE -> WearContainer.cloudMusicSearchApi
                            .search(keyword, 1)
                            .map { it.toWearSongItem() }
                    }
                }
                if (activeRequestId != requestId) return@launch
                _state.update { it.copy(loading = false, results = songs, errorMessage = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (activeRequestId != requestId) return@launch
                NPLogger.w(TAG, "搜索失败 source=$source keyword=$keyword", e)
                _state.update {
                    it.copy(
                        loading = false,
                        results = emptyList(),
                        errorMessage = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "搜索失败，请检查网络后重试"
                    )
                }
            }
        }
    }
}
