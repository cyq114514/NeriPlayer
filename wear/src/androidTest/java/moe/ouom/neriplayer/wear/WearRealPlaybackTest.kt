package moe.ouom.neriplayer.wear

import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import moe.ouom.neriplayer.core.player.PlayerManager
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 真实音源播放链路验证：B 站搜索 -> 点击首条结果 -> 播放器解析 URL 并开始播放。
 * 依赖模拟器网络与 B 站公开接口，单独作为一个非门禁的 CI 任务运行并归档实际结果。
 */
@RunWith(AndroidJUnit4::class)
class WearRealPlaybackTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun exists(tag: String): Boolean {
        return runCatching {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }.getOrDefault(false)
    }

    private fun settle(ms: Long = 400L) {
        composeRule.waitForIdle()
        Thread.sleep(ms)
        composeRule.waitForIdle()
    }

    private fun waitForTag(tag: String, timeoutMs: Long) {
        composeRule.waitUntil(timeoutMs) { exists(tag) }
        settle(300L)
    }

    private fun ensureVisible(tag: String): Boolean {
        if (exists(tag)) return true
        runCatching {
            composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag(tag))
        }
        settle(200L)
        if (exists(tag)) return true
        repeat(12) {
            if (exists(tag)) return true
            runCatching {
                composeRule.onRoot().performTouchInput {
                    val delta = height * 0.18f
                    swipe(
                        start = Offset(center.x, center.y + delta),
                        end = Offset(center.x, center.y - delta),
                        durationMillis = 700L
                    )
                }
            }
            composeRule.waitForIdle()
        }
        return exists(tag)
    }

    /** 节点中心是否落在安全可视区内：圆屏边缘/列表端部节点的中心可能已出屏，直接点击会落空。 */
    private fun nodeCenterInside(tag: String): Boolean {
        return runCatching {
            val metrics = InstrumentationRegistry.getInstrumentation()
                .targetContext.resources.displayMetrics
            val bounds = composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().first().boundsInRoot
            val centerX = (bounds.left + bounds.right) / 2f
            val centerY = (bounds.top + bounds.bottom) / 2f
            val marginX = metrics.widthPixels * 0.06f
            val marginY = metrics.heightPixels * 0.10f
            centerX > marginX && centerX < metrics.widthPixels - marginX &&
                centerY > marginY && centerY < metrics.heightPixels - marginY
        }.getOrDefault(false)
    }

    private fun clickTag(tag: String) {
        if (!ensureVisible(tag)) {
            throw AssertionError("找不到可点击节点: $tag")
        }
        var attempts = 0
        while (attempts < 8 && !nodeCenterInside(tag)) {
            runCatching {
                composeRule.onRoot().performTouchInput {
                    val distance = height * 0.20f
                    swipe(
                        start = Offset(center.x, center.y + distance),
                        end = Offset(center.x, center.y - distance),
                        durationMillis = 500L
                    )
                }
            }
            composeRule.waitForIdle()
            if (!exists(tag)) {
                ensureVisible(tag)
            }
            attempts++
        }
        composeRule.onNodeWithTag(tag).performClick()
        settle(200L)
    }

    @Test
    fun bilibiliSearchAndPlayFirstResult() {
        waitForTag("wear_home", 120_000L)
        composeRule.waitUntil(90_000L) { PlayerManager.isPlayerInitialized() }
        Log.i(TAG, "player initialized")

        clickTag("home_search")
        waitForTag("wear_search", 60_000L)

        if (!ensureVisible("search_input")) {
            throw AssertionError("找不到搜索输入框")
        }
        composeRule.onNodeWithTag("search_input").performTextInput("周杰伦 晴天")
        settle(300L)
        Log.i(TAG, "keyword input done")
        clickTag("search_submit")

        // 搜索结果可能位于首屏之外：等待期间同步滚动，确保条目进入组合并可点击
        composeRule.waitUntil(120_000L) { ensureVisible("search_result_0") }
        settle(400L)
        Log.i(TAG, "search result ready")
        clickTag("search_result_0")

        composeRule.waitUntil(120_000L) { PlayerManager.currentSongFlow.value != null }
        settle(200L)
        val song = PlayerManager.currentSongFlow.value
        Log.i(TAG, "currentSong=${song?.name} singer=${song?.artist} channel=${song?.channelId}")

        composeRule.waitUntil(150_000L) {
            PlayerManager.isPlayingFlow.value || PlayerManager.playbackPositionFlow.value > 0L
        }
        Thread.sleep(1_500L)
        val playing = PlayerManager.isPlayingFlow.value
        val position = PlayerManager.playbackPositionFlow.value
        val mediaUrl = PlayerManager.currentMediaUrlFlow.value
        Log.i(TAG, "playback playing=$playing positionMs=$position mediaUrl=${mediaUrl?.take(48)}")
        assertTrue("真实播放链路未打通: playing=$playing positionMs=$position", playing || position > 0L)
    }

    private companion object {
        const val TAG = "WearRealPlaybackTest"
    }
}
