package moe.ouom.neriplayer.wear

import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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

    private fun waitForTag(tag: String, timeoutMs: Long = 20_000L) {
        composeRule.waitUntil(timeoutMs) { exists(tag) }
        composeRule.waitForIdle()
    }

    private fun scrollUntilExists(tag: String) {
        repeat(8) {
            if (exists(tag)) return
            runCatching {
                composeRule.onRoot().performTouchInput { swipeUp() }
            }
            composeRule.waitForIdle()
        }
    }

    private fun clickTag(tag: String) {
        if (!exists(tag)) scrollUntilExists(tag)
        composeRule.waitUntil(10_000L) { exists(tag) }
        composeRule.onNodeWithTag(tag).performClick()
        composeRule.waitForIdle()
    }

    private fun pressBack() {
        Espresso.pressBack()
        composeRule.waitForIdle()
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
        composeRule.onNodeWithTag("wear_home").assertIsDisplayed()
        captureScreenshot("01-home")

        clickTag("home_settings")
        waitForTag("wear_settings")
        composeRule.onNodeWithTag("wear_settings").assertIsDisplayed()
        captureScreenshot("02-settings")

        clickTag("settings_quality")
        waitForTag("wear_quality")
        captureScreenshot("03-quality")
        pressBack()
        waitForTag("wear_settings")

        clickTag("settings_about")
        waitForTag("wear_about")
        captureScreenshot("04-about")
        pressBack()
        waitForTag("wear_settings")

        clickTag("settings_license")
        waitForTag("wear_license")
        captureScreenshot("05-license")
    }

    @Test
    fun searchFlowWithoutNetwork() {
        waitForTag("wear_home")
        clickTag("home_search")
        waitForTag("wear_search")
        composeRule.onNodeWithTag("wear_search").assertIsDisplayed()
        captureScreenshot("06-search")

        // 切换音源：B站 -> 网易云 -> B站
        clickTag("search_source")
        clickTag("search_source")
        composeRule.waitForIdle()

        if (!exists("search_input")) scrollUntilExists("search_input")
        composeRule.onNodeWithTag("search_input").performTextInput("test")
        composeRule.waitForIdle()
        captureScreenshot("07-search-input")

        // 空结果/输入态下点击搜索按钮不得崩溃
        clickTag("search_submit")
        composeRule.waitForIdle()
    }

    @Test
    fun playerQueueAndLyricsScreensOpen() {
        waitForTag("wear_home")
        clickTag("home_playing")
        waitForTag("wear_player")
        composeRule.onNodeWithTag("wear_player").assertIsDisplayed()
        captureScreenshot("08-player")

        clickTag("player_queue")
        waitForTag("wear_queue")
        composeRule.onNodeWithTag("wear_queue").assertIsDisplayed()
        captureScreenshot("09-queue")
        pressBack()
        waitForTag("wear_player")

        clickTag("player_lyrics")
        waitForTag("wear_lyrics")
        composeRule.onNodeWithTag("wear_lyrics").assertIsDisplayed()
        captureScreenshot("10-lyrics")
    }

    @Test
    fun playlistsScreenOpens() {
        waitForTag("wear_home")
        clickTag("home_playlists")
        waitForTag("wear_playlists")
        composeRule.onNodeWithTag("wear_playlists").assertIsDisplayed()
        captureScreenshot("11-playlists")
    }
}
