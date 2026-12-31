package moe.ouom.neriplayer.wear.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import moe.ouom.neriplayer.common.logging.NPLogger
import moe.ouom.neriplayer.core.player.PlayerManager
import moe.ouom.neriplayer.wear.data.WEAR_QUALITY_OPTIONS
import moe.ouom.neriplayer.wear.data.WearAccountStore
import moe.ouom.neriplayer.wear.data.WearPlayback
import moe.ouom.neriplayer.wear.data.qualityLabelForKey
import moe.ouom.neriplayer.wear.data.repeatModeLabel
import moe.ouom.neriplayer.wear.wiring.WearContainer

@Composable
fun SettingsScreen(
    onOpenAccounts: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenLicense: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberTransformingLazyColumnState()
    val shuffleEnabled by PlayerManager.shuffleModeFlow.collectAsStateWithLifecycle()
    val repeatMode by PlayerManager.repeatModeFlow.collectAsStateWithLifecycle()
    val accountState by WearAccountStore.accountState.collectAsStateWithLifecycle()
    var qualityLabel by remember { mutableStateOf(qualityLabelForKey("exhigh")) }

    LaunchedEffect(Unit) {
        WearAccountStore.ensureObserving()
        try {
            WearContainer.settingsRepo.audioQualityFlow.collect { key ->
                qualityLabel = qualityLabelForKey(key)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            NPLogger.w("WearSettings", "读取音质偏好失败，使用默认档位显示", e)
        }
    }

    val accountSummary = buildList {
        if (accountState.neteaseLoggedIn) add("网易云")
        if (accountState.biliLoggedIn) add("B站")
    }.let { logged ->
        if (logged.isEmpty()) "未登录 · 点击扫码" else "已登录：${logged.joinToString(" / ")}"
    }

    AppScaffold {
        ScreenScaffold(
            scrollState = scrollState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("wear_settings")
        ) { contentPadding ->
            TransformingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = scrollState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item(key = "header") {
                    ListHeader { Text("设置") }
                }
                item(key = "accounts") {
                    WearMenuCard(
                        title = "账号与云端歌单",
                        subtitle = accountSummary,
                        onClick = onOpenAccounts,
                        modifier = Modifier.testTag("settings_accounts")
                    )
                }
                item(key = "quality") {
                    WearMenuCard(
                        title = "音质选择",
                        subtitle = qualityLabel,
                        onClick = onOpenQuality,
                        modifier = Modifier.testTag("settings_quality")
                    )
                }
                item(key = "shuffle") {
                    SwitchButton(
                        checked = shuffleEnabled,
                        onCheckedChange = { enabled ->
                            PlayerManager.setShuffle(enabled)
                            if (enabled) WearPlayback.startService(context, "wear_settings_shuffle")
                        },
                        label = { Text("随机播放") },
                        secondaryLabel = { Text(if (shuffleEnabled) "已开启" else "已关闭") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_shuffle")
                    )
                }
                item(key = "repeat") {
                    WearMenuCard(
                        title = "循环模式",
                        subtitle = "${repeatModeLabel(repeatMode)} · 点击切换",
                        onClick = { PlayerManager.cycleRepeatMode() },
                        modifier = Modifier.testTag("settings_repeat")
                    )
                }
                item(key = "about") {
                    WearMenuCard(
                        title = "关于项目",
                        subtitle = "NeriPlayer-Wear 实验版",
                        onClick = onOpenAbout,
                        modifier = Modifier.testTag("settings_about")
                    )
                }
                item(key = "license") {
                    WearMenuCard(
                        title = "开源协议",
                        subtitle = "GNU GPL v3.0",
                        onClick = onOpenLicense,
                        modifier = Modifier.testTag("settings_license")
                    )
                }
            }
        }
    }
}

@Composable
fun QualityScreen(onBack: () -> Unit) {
    val scrollState = rememberTransformingLazyColumnState()
    val scope = rememberCoroutineScope()
    var selectedKey by remember { mutableStateOf("exhigh") }

    LaunchedEffect(Unit) {
        try {
            WearContainer.settingsRepo.audioQualityFlow.collect { key -> selectedKey = key }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            NPLogger.w("WearSettings", "读取音质偏好失败", e)
        }
    }

    AppScaffold {
        ScreenScaffold(
            scrollState = scrollState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("wear_quality")
        ) { contentPadding ->
            TransformingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = scrollState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item(key = "header") {
                    ListHeader { Text("音质选择") }
                }
                items(
                    items = WEAR_QUALITY_OPTIONS,
                    key = { option -> "quality:${option.key}" }
                ) { option ->
                    val selected = option.key == selectedKey
                    WearMenuCard(
                        title = option.label,
                        subtitle = if (selected) "当前使用" else null,
                        onClick = {
                            scope.launch {
                                runCatching {
                                    WearContainer.settingsRepo.setAudioQuality(option.key)
                                    if (PlayerManager.isPlayerInitialized() && PlayerManager.currentSongFlow.value != null) {
                                        PlayerManager.changeCurrentPlaybackQuality(option.key)
                                    }
                                }.onFailure { error ->
                                    NPLogger.w("WearSettings", "切换音质失败 key=${option.key}", error)
                                }
                                selectedKey = option.key
                                onBack()
                            }
                        },
                        colors = if (selected) {
                            CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else {
                            CardDefaults.cardColors()
                        },
                        modifier = Modifier.testTag("quality_${option.key}")
                    )
                }
            }
        }
    }
}
