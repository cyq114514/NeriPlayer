package moe.ouom.neriplayer.wear

import android.util.Log
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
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

    private fun waitForTag(tag: String, timeoutMs: Long) {
        composeRule.waitUntil(timeoutMs) { exists(tag) }
        composeRule.waitForIdle()
    }

    private fun scrollUntilExists(tag: String): Boolean {
        repeat(8) {
            if (exists(tag)) return true
            runCatching { composeRule.onRoot().performTouchInput { swipeUp() } }
            composeRule.waitForIdle()
        }
        return exists(tag)
    }

    private fun clickTag(tag: String) {
        if (!exists(tag) && !scrollUntilExists(tag)) {
            throw AssertionError("找不到可点击节点: $tag")
        }
        composeRule.onNodeWithTag(tag).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun bilibiliSearchAndPlayFirstResult() {
        waitForTag("wear_home", 20_000L)
        composeRule.waitUntil(40_000L) { PlayerManager.isPlayerInitialized() }
        Log.i(TAG, "player initialized")

        clickTag("home_search")
        waitForTag("wear_search", 15_000L)

        if (!scrollUntilExists("search_input")) {
            throw AssertionError("找不到搜索输入框")
        }
        composeRule.onNodeWithTag("search_input").performTextInput("周杰伦 晴天")
        composeRule.waitForIdle()
        clickTag("search_submit")

        composeRule.waitUntil(60_000L) { exists("search_result_0") }
        composeRule.waitForIdle()
        Log.i(TAG, "search result ready")
        clickTag("search_result_0")

        composeRule.waitUntil(60_000L) { PlayerManager.currentSongFlow.value != null }
        val song = PlayerManager.currentSongFlow.value
        Log.i(TAG, "currentSong=${song?.name} singer=${song?.artist} channel=${song?.channelId}")

        composeRule.waitUntil(60_000L) {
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
