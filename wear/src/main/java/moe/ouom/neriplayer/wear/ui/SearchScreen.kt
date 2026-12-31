package moe.ouom.neriplayer.wear.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.CompactButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import kotlinx.coroutines.launch
import moe.ouom.neriplayer.core.player.PlayerManager
import moe.ouom.neriplayer.data.model.SongItem
import moe.ouom.neriplayer.wear.R
import moe.ouom.neriplayer.wear.data.WearFavorites
import moe.ouom.neriplayer.wear.data.WearPlayback
import moe.ouom.neriplayer.wear.data.WearSearchHistoryStore
import moe.ouom.neriplayer.wear.data.WearSearchStore
import moe.ouom.neriplayer.wear.data.formatDurationMs

@Composable
fun SearchScreen(
    playerReady: Boolean,
    onPlayed: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberTransformingLazyColumnState()
    val state by WearSearchStore.state.collectAsStateWithLifecycle()
    val history by WearSearchHistoryStore.history.collectAsStateWithLifecycle()
    val playlists by PlayerManager.playlistsFlow.collectAsStateWithLifecycle()
    val errorMessage = state.errorMessage
    val results = state.results

    LaunchedEffect(Unit) {
        WearSearchHistoryStore.ensureLoaded(context)
    }

    val submitSearch: () -> Unit = {
        val keyword = state.query.trim()
        if (keyword.isNotEmpty()) {
            WearSearchHistoryStore.record(context, keyword)
        }
        WearSearchStore.submit()
    }

    val playResult: (List<SongItem>, Int) -> Unit = { songs, index ->
        if (!playerReady) {
            Toast.makeText(context.applicationContext, "播放器正在初始化，请稍候", Toast.LENGTH_SHORT).show()
        } else {
            PlayerManager.playPlaylist(songs, index)
            WearPlayback.startService(context, "wear_search")
            onPlayed()
        }
    }

    AppScaffold {
        ScreenScaffold(
            scrollState = scrollState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("wear_search")
        ) { contentPadding ->
            TransformingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = scrollState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item(key = "header") {
                    ListHeader { Text("音乐搜索") }
                }
                item(key = "source") {
                    WearMenuCard(
                        title = "音源：${state.source.label}",
                        subtitle = "点击切换 B站 / 网易云",
                        icon = Icons.Filled.Search,
                        onClick = { WearSearchStore.toggleSource() },
                        modifier = Modifier.testTag("search_source")
                    )
                }
                item(key = "input") {
                    SearchInputBox(
                        query = state.query,
                        onQueryChange = WearSearchStore::updateQuery,
                        onSubmit = submitSearch
                    )
                }
                if (!playerReady) {
                    item(key = "init_hint") {
                        Text(
                            text = "播放器初始化中…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                when {
                    state.loading -> item(key = "loading") {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .size(28.dp)
                                    .testTag("search_loading")
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "搜索中…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    errorMessage != null -> item(key = "error") {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("search_error")
                            )
                            Spacer(Modifier.height(6.dp))
                            CompactButton(
                                onClick = submitSearch,
                                label = { Text("重试") },
                                modifier = Modifier.testTag("search_retry")
                            )
                        }
                    }

                    state.searched && results.isEmpty() -> item(key = "empty") {
                        Text(
                            text = "没有找到结果",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("search_empty")
                        )
                    }

                    results.isNotEmpty() -> item(key = "result_header") {
                        ListHeader { Text("结果 ${results.size}") }
                    }
                }

                if (!state.loading && results.isEmpty() && history.isNotEmpty()) {
                    item(key = "history_header") {
                        ListHeader { Text("最近搜索") }
                    }
                    itemsIndexed(
                        items = history,
                        key = { index, keyword -> "history:$index:$keyword" }
                    ) { index, keyword ->
                        WearMenuCard(
                            title = keyword,
                            subtitle = "点击直接搜索",
                            onClick = {
                                WearSearchStore.updateQuery(keyword)
                                WearSearchHistoryStore.record(context, keyword)
                                WearSearchStore.submit()
                            },
                            modifier = Modifier.testTag("search_history_$index")
                        )
                    }
                    item(key = "history_clear") {
                        CompactButton(
                            onClick = { WearSearchHistoryStore.clear(context) },
                            label = { Text("清空搜索历史") },
                            modifier = Modifier.testTag("search_history_clear")
                        )
                    }
                }

                itemsIndexed(
                    items = results,
                    key = { index, song -> "result:${song.channelId}:${song.id}:$index" }
                ) { index, song ->
                    val favorited = WearFavorites.isSongFavorited(playlists, song, context)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        WearMenuCard(
                            title = song.name,
                            subtitle = buildString {
                                append(song.artist)
                                if (song.durationMs > 0L) {
                                    append(" · ")
                                    append(formatDurationMs(song.durationMs))
                                }
                            },
                            onClick = { playResult(results, index) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("search_result_$index")
                        )
                        IconButton(
                            onClick = {
                                scope.launch {
                                    val added = runCatching {
                                        WearFavorites.toggleSong(song, context)
                                    }.getOrNull() ?: return@launch
                                    Toast.makeText(
                                        context.applicationContext,
                                        if (added) "已加入我喜欢" else "已移出我喜欢",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("search_fav_$index")
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (favorited) R.drawable.ic_wear_favorite else R.drawable.ic_wear_favorite_border
                                ),
                                contentDescription = if (favorited) "取消喜欢" else "喜欢",
                                tint = if (favorited) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchInputBox(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val containerColor = MaterialTheme.colorScheme.surfaceContainer
    val textColor = MaterialTheme.colorScheme.onSurface
    val placeholderColor = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .weight(1f)
                    .testTag("search_input"),
                singleLine = true,
                textStyle = TextStyle(color = textColor, fontSize = 15.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        onSubmit()
                        focusManager.clearFocus()
                    }
                ),
                decorationBox = { innerTextField ->
                    Box {
                        if (query.isEmpty()) {
                            Text(
                                text = "输入关键词",
                                style = MaterialTheme.typography.bodyMedium,
                                color = placeholderColor,
                                maxLines = 1
                            )
                        }
                        innerTextField()
                    }
                }
            )
            CompactButton(
                onClick = {
                    onSubmit()
                    focusManager.clearFocus()
                },
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "搜索"
                    )
                },
                modifier = Modifier.testTag("search_submit")
            )
        }
    }
}
