package moe.ouom.neriplayer.wear.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

internal const val WEAR_SEARCH_HISTORY_LIMIT = 12

internal object WearSearchHistoryLogic {
    fun addKeyword(
        current: List<String>,
        rawKeyword: String,
        limit: Int = WEAR_SEARCH_HISTORY_LIMIT
    ): List<String> {
        val keyword = rawKeyword.trim()
        if (keyword.isEmpty() || limit <= 0) return current
        return buildList {
            add(keyword)
            current.forEach { existing ->
                if (!existing.equals(keyword, ignoreCase = true) && size < limit) {
                    add(existing)
                }
            }
        }
    }

    fun removeKeyword(current: List<String>, keyword: String): List<String> {
        return current.filterNot { it.equals(keyword.trim(), ignoreCase = true) }
    }

    fun encode(items: List<String>): String {
        val array = JSONArray()
        items.forEach { array.put(it) }
        return array.toString()
    }

    fun decode(raw: String?, limit: Int = WEAR_SEARCH_HISTORY_LIMIT): List<String> {
        if (raw.isNullOrBlank() || limit <= 0) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList<String> {
                for (index in 0 until array.length()) {
                    val value = array.optString(index, "").trim()
                    if (value.isNotEmpty() && none { it.equals(value, ignoreCase = true) }) {
                        add(value)
                        if (size >= limit) break
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * 手表端搜索历史：使用轻量 SharedPreferences 持久化最近 12 条关键词，
 * 减少在小屏上反复输入。
 */
object WearSearchHistoryStore {
    private const val PREFS_NAME = "wear_search_history"
    private const val KEY_KEYWORDS = "keywords_json"

    @Volatile
    private var appContext: Context? = null

    private val _history = MutableStateFlow<List<String>>(emptyList())
    val history: StateFlow<List<String>> = _history.asStateFlow()

    fun ensureLoaded(context: Context) {
        if (appContext != null) return
        synchronized(this) {
            if (appContext != null) return
            val ctx = context.applicationContext
            appContext = ctx
            val raw = runCatching {
                ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString(KEY_KEYWORDS, null)
            }.getOrNull()
            _history.value = WearSearchHistoryLogic.decode(raw)
        }
    }

    fun record(context: Context, keyword: String) {
        ensureLoaded(context)
        val updated = WearSearchHistoryLogic.addKeyword(_history.value, keyword)
        if (updated == _history.value) return
        _history.value = updated
        persist(updated)
    }

    fun remove(context: Context, keyword: String) {
        ensureLoaded(context)
        val updated = WearSearchHistoryLogic.removeKeyword(_history.value, keyword)
        if (updated == _history.value) return
        _history.value = updated
        persist(updated)
    }

    fun clear(context: Context) {
        ensureLoaded(context)
        if (_history.value.isEmpty()) return
        _history.value = emptyList()
        persist(emptyList())
    }

    private fun persist(items: List<String>) {
        val ctx = appContext ?: return
        runCatching {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_KEYWORDS, WearSearchHistoryLogic.encode(items))
                .apply()
        }
    }
}
