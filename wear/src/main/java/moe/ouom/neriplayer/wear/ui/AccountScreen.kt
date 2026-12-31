package moe.ouom.neriplayer.wear.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.CompactButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import kotlinx.coroutines.delay
import moe.ouom.neriplayer.wear.data.WearAccountStore
import moe.ouom.neriplayer.wear.data.WearCloudPlatform
import moe.ouom.neriplayer.wear.data.WearQrBitmap
import moe.ouom.neriplayer.wear.data.WearQrStatus

@Composable
fun AccountScreen(
    onStartQrLogin: (WearCloudPlatform) -> Unit
) {
    val scrollState = rememberTransformingLazyColumnState()
    val state by WearAccountStore.accountState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        WearAccountStore.ensureObserving()
    }

    AppScaffold {
        ScreenScaffold(
            scrollState = scrollState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("wear_accounts")
        ) { contentPadding ->
            TransformingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = scrollState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item(key = "header") {
                    ListHeader { Text("账号与云端歌单") }
                }
                item(key = "netease") {
                    WearMenuCard(
                        title = "网易云音乐",
                        subtitle = if (state.neteaseLoggedIn) {
                            "已登录 · ${state.neteasePlaylists.size} 个歌单 · 点击退出"
                        } else {
                            "未登录 · 点击扫码登录"
                        },
                        onClick = {
                            if (state.neteaseLoggedIn) {
                                WearAccountStore.logout(WearCloudPlatform.NETEASE)
                            } else {
                                onStartQrLogin(WearCloudPlatform.NETEASE)
                            }
                        },
                        modifier = Modifier.testTag("account_netease")
                    )
                }
                item(key = "bilibili") {
                    WearMenuCard(
                        title = "哔哩哔哩",
                        subtitle = if (state.biliLoggedIn) {
                            "已登录 · ${state.biliPlaylists.size} 个收藏夹 · 点击退出"
                        } else {
                            "未登录 · 点击扫码登录"
                        },
                        onClick = {
                            if (state.biliLoggedIn) {
                                WearAccountStore.logout(WearCloudPlatform.BILIBILI)
                            } else {
                                onStartQrLogin(WearCloudPlatform.BILIBILI)
                            }
                        },
                        modifier = Modifier.testTag("account_bilibili")
                    )
                }
                if (state.neteaseLoggedIn || state.biliLoggedIn) {
                    item(key = "refresh") {
                        CompactButton(
                            onClick = {
                                WearAccountStore.refreshNeteasePlaylists()
                                WearAccountStore.refreshBiliPlaylists()
                            },
                            label = { Text("刷新云端歌单") },
                            modifier = Modifier.testTag("account_refresh")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun QrLoginScreen(
    platform: WearCloudPlatform,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberTransformingLazyColumnState()
    val qrState by WearAccountStore.qrState.collectAsStateWithLifecycle()

    LaunchedEffect(platform) {
        WearAccountStore.startQrLogin(context, platform)
    }

    DisposableEffect(platform) {
        onDispose { WearAccountStore.cancelQrLogin() }
    }

    LaunchedEffect(qrState.status) {
        if (qrState.status == WearQrStatus.CONFIRMED) {
            delay(800L)
            onDone()
        }
    }

    val qrBitmap = remember(qrState.qrContent) {
        qrState.qrContent?.let { WearQrBitmap.generate(it, sizePx = 320) }
    }

    AppScaffold {
        ScreenScaffold(
            scrollState = scrollState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("wear_qr_login")
        ) { contentPadding ->
            TransformingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = scrollState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item(key = "header") {
                    ListHeader { Text("${platform.label}扫码登录") }
                }
                when (qrState.status) {
                    WearQrStatus.LOADING, WearQrStatus.IDLE -> item(key = "loading") {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = qrState.message.ifBlank { "正在生成二维码…" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    WearQrStatus.WAITING_SCAN, WearQrStatus.SCANNED_CONFIRM -> {
                        if (qrBitmap != null) {
                            item(key = "qr") {
                                Box(
                                    modifier = Modifier
                                        .size(136.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White)
                                        .padding(6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        bitmap = qrBitmap.asImageBitmap(),
                                        contentDescription = "${platform.label}登录二维码",
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("qr_image")
                                    )
                                }
                            }
                        }
                        item(key = "hint") {
                            Text(
                                text = qrState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (qrState.status == WearQrStatus.SCANNED_CONFIRM) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("qr_hint")
                            )
                        }
                    }

                    WearQrStatus.CONFIRMED -> item(key = "confirmed") {
                        Text(
                            text = qrState.message.ifBlank { "登录成功" },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                    }

                    WearQrStatus.EXPIRED, WearQrStatus.ERROR -> item(key = "retry") {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = qrState.message.ifBlank { "二维码不可用" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            CompactButton(
                                onClick = { WearAccountStore.startQrLogin(context, platform) },
                                label = { Text("刷新二维码") },
                                modifier = Modifier.testTag("qr_refresh")
                            )
                        }
                    }
                }
            }
        }
    }
}
