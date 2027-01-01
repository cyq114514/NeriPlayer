package moe.ouom.neriplayer.wear

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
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
import java.io.File
import java.io.FileOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 手表端冒烟测试：不依赖真实网络与账号，只验证页面可打开、可切换、可输入，不崩溃。
 * 在圆屏/方屏/非 Wear 模拟器上分别运行，并由 workflow 收集截图。
 */
@RunWith(AndroidJUnit4::class)
class WearSmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun exists(tag: String): Boolean {
        return runCatching {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }.getOrDefault(false)
    }

    private fun settle(ms: Long = 500L) {
        composeRule.waitForIdle()
        Thread.sleep(ms)
        composeRule.waitForIdle()
    }

    private fun waitForPlayerInitialized(timeoutMs: Long = 90_000L) {
        composeRule.waitUntil(timeoutMs) { PlayerManager.isPlayerInitialized() }
    }

    private fun waitForTag(tag: String, timeoutMs: Long = 150_000L) {
        // CI 模拟器为 SwiftShader 软渲染，手表镜像上单帧可达数秒甚至数十秒，
        // 需要远大于真机的等待上限；超时消息带上 tag 便于定位卡住的页面
        runCatching { composeRule.waitUntil(timeoutMs) { exists(tag) } }
            .onFailure { error -> throw AssertionError("等待节点超时: $tag", error) }
        settle(300L)
    }

    /** 优先通过列表语义直接滚动到目标节点，失败时改用小幅慢速拖拽，避免快速滑动跳过短列表中的条目。 */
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
            val rootBounds = composeRule.onRoot().fetchSemanticsNodes().first().boundsInRoot
            val bounds = composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().first().boundsInRoot
            val centerX = (bounds.left + bounds.right) / 2f
            val centerY = (bounds.top + bounds.bottom) / 2f
            val marginX = rootBounds.width * 0.06f
            val marginY = rootBounds.height * 0.10f
            centerX > rootBounds.left + marginX &&
                centerX < rootBounds.right - marginX &&
                centerY > rootBounds.top + marginY &&
                centerY < rootBounds.bottom - marginY
        }.getOrDefault(false)
    }

    private fun clickTag(tag: String) {
        if (!ensureVisible(tag)) {
            throw AssertionError("找不到可点击节点: $tag")
        }
        // 把节点中心挪进可视区中央后再点击，避免圆屏边缘节点点击落空导致导航未发生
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

    private fun pressBack() {
        composeRule.activityRule.scenario.onActivity { activity ->
            activity.onBackPressedDispatcher.onBackPressed()
        }
        settle(200L)
    }

    private fun captureScreenshot(name: String) {
        runCatching {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return@runCatching
            val dir = File(instrumentation.targetContext.getExternalFilesDir(null), "wear-screenshots")
            if (!dir.exists()) dir.mkdirs()
            FileOutputStream(File(dir, "$name.png")).use { output ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
            }
        }
    }

    @Test
    fun homeAndSettingsFlow() {
        waitForTag("wear_home")
        waitForPlayerInitialized()
        settle(700L)
        composeRule.onNodeWithTag("wear_home").assertIsDisplayed()
        captureScreenshot("01-home")

        clickTag("home_settings")
        waitForTag("wear_settings")
        composeRule.onNodeWithTag("wear_settings").assertIsDisplayed()
        settle(500L)
        captureScreenshot("02-settings")

        clickTag("settings_accounts")
        waitForTag("wear_accounts")
        composeRule.onNodeWithTag("wear_accounts").assertIsDisplayed()
        settle(500L)
        captureScreenshot("12-accounts")
        pressBack()
        waitForTag("wear_settings")

        clickTag("settings_quality")
        waitForTag("wear_quality")
        settle(500L)
        captureScreenshot("03-quality")
        pressBack()
        waitForTag("wear_settings")

        clickTag("settings_about")
        waitForTag("wear_about")
        settle(500L)
        captureScreenshot("04-about")
        pressBack()
        waitForTag("wear_settings")

        clickTag("settings_license")
        waitForTag("wear_license")
        settle(500L)
        captureScreenshot("05-license")
    }

    @Test
    fun searchFlowWithoutNetwork() {
        waitForTag("wear_home")
        waitForPlayerInitialized()
        settle(600L)
        clickTag("home_search")
        waitForTag("wear_search")
        composeRule.onNodeWithTag("wear_search").assertIsDisplayed()
        settle(500L)
        captureScreenshot("06-search")

        // 切换音源：B站 -> 网易云 -> B站，只验证状态切换不崩溃，不触发真实搜索
        clickTag("search_source")
        clickTag("search_source")
        settle(200L)

        if (!ensureVisible("search_input")) {
            throw AssertionError("找不到搜索输入框")
        }
        composeRule.onNodeWithTag("search_input").performTextInput("test")
        settle(400L)
        captureScreenshot("07-search-input")
    }

    @Test
    fun playerQueueAndLyricsScreensOpen() {
        waitForTag("wear_home")
        waitForPlayerInitialized()
        settle(600L)
        clickTag("home_playing")
        waitForTag("wear_player")
        composeRule.onNodeWithTag("wear_player").assertIsDisplayed()
        settle(500L)
        captureScreenshot("08-player")

        clickTag("player_queue")
        waitForTag("wear_queue")
        composeRule.onNodeWithTag("wear_queue").assertIsDisplayed()
        settle(500L)
        captureScreenshot("09-queue")
        pressBack()
        waitForTag("wear_player")

        clickTag("player_lyrics")
        waitForTag("wear_lyrics")
        composeRule.onNodeWithTag("wear_lyrics").assertIsDisplayed()
        settle(500L)
        captureScreenshot("10-lyrics")
    }

    @Test
    fun playlistsAndHistoryScreensOpen() {
        waitForTag("wear_home")
        waitForPlayerInitialized()
        settle(600L)
        clickTag("home_playlists")
        waitForTag("wear_playlists")
        composeRule.onNodeWithTag("wear_playlists").assertIsDisplayed()
        settle(500L)
        captureScreenshot("11-playlists")
        pressBack()
        waitForTag("wear_home")

        clickTag("home_history")
        waitForTag("wear_history")
        composeRule.onNodeWithTag("wear_history").assertIsDisplayed()
        settle(500L)
        captureScreenshot("13-history")
    }
}
