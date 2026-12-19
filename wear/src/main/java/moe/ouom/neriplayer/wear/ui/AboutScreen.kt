package moe.ouom.neriplayer.wear.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import moe.ouom.neriplayer.wear.BuildConfig

@Composable
fun AboutScreen() {
    val scrollState = rememberTransformingLazyColumnState()
    val paragraphs = listOf(
        "NeriPlayer-Wear 实验版",
        "基于上游 NeriPlayer 的业务模块（播放引擎、音源接口、歌词解析、数据库与设置）构建的原生 Wear Material 3 手表客户端。",
        "版本：${BuildConfig.VERSION_NAME}",
        "上游项目：https://github.com/cwuom/NeriPlayer",
        "本实验项目遵循 GNU General Public License v3.0，保留上游版权声明与作者署名。"
    )

    InfoScreenScaffold(
        testTag = "wear_about",
        title = "关于项目",
        paragraphs = paragraphs,
        scrollState = scrollState
    )
}

@Composable
fun LicenseScreen() {
    val scrollState = rememberTransformingLazyColumnState()
    val paragraphs = listOf(
        "GNU General Public License v3.0",
        "本程序是自由软件：你可以再分发之和/或依照由自由软件基金会发布的 GNU 通用公共许可证修改之，无论是版本 3 许可证，或是（按你的选择）任何更新版本。",
        "本程序是基于使用目的而加以分发，并不提供任何担保；亦没有适销性或特定用途适用性的默示担保。",
        "完整协议文本：https://www.gnu.org/licenses/gpl-3.0.html",
        "上游 NeriPlayer 项目：https://github.com/cwuom/NeriPlayer（GPL-3.0）"
    )

    InfoScreenScaffold(
        testTag = "wear_license",
        title = "开源协议",
        paragraphs = paragraphs,
        scrollState = scrollState
    )
}

@Composable
private fun InfoScreenScaffold(
    testTag: String,
    title: String,
    paragraphs: List<String>,
    scrollState: androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
) {
    AppScaffold {
        ScreenScaffold(
            scrollState = scrollState,
            modifier = Modifier
                .fillMaxSize()
                .testTag(testTag)
        ) { contentPadding ->
            TransformingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = scrollState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item(key = "header") {
                    ListHeader { Text(title) }
                }
                paragraphs.forEachIndexed { index, paragraph ->
                    item(key = "paragraph:$index") {
                        Text(
                            text = paragraph,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Start,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
