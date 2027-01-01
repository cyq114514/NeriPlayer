package moe.ouom.neriplayer.wear.tile

import android.content.Context
import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.DimensionBuilders.wrap
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.expression.ProtoLayoutExperimental
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import moe.ouom.neriplayer.core.player.PlayerManager
import moe.ouom.neriplayer.wear.MainActivity
import moe.ouom.neriplayer.wear.data.WearPlayback
import moe.ouom.neriplayer.wear.ui.WearRoutes

/**
 * Wear OS 快捷播放磁贴：
 * 展示当前播放状态，支持在磁贴内一键播放/暂停，或直接跳转播放页与搜索页。
 */
class NeriWearTileService : TileService() {

    override fun onTileRequest(
        requestParams: RequestBuilders.TileRequest
    ): ListenableFuture<TileBuilders.Tile> {
        return CallbackToFutureAdapter.getFuture { completer ->
            handleClickAction(requestParams.currentState.lastClickableId)
            val tile = buildTile(this)
            completer.set(tile)
            "neri_wear_tile"
        }
    }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest
    ): ListenableFuture<ResourceBuilders.Resources> {
        return CallbackToFutureAdapter.getFuture { completer ->
            completer.set(
                ResourceBuilders.Resources.Builder()
                    .setVersion(RESOURCES_VERSION)
                    .build()
            )
            "neri_wear_tile_resources"
        }
    }

    private fun handleClickAction(clickableId: String) {
        if (clickableId != CLICK_TOGGLE_PLAY) return
        if (PlayerManager.isPlayerInitialized() && PlayerManager.currentSongFlow.value != null) {
            PlayerManager.togglePlayPause()
            WearPlayback.startService(applicationContext, "wear_tile_toggle")
        }
    }

    private fun buildTile(context: Context): TileBuilders.Tile {
        val currentSong = PlayerManager.currentSongFlow.value
        val isPlaying = PlayerManager.isPlayingFlow.value
        val title = currentSong?.name?.takeIf { it.isNotBlank() } ?: "NeriPlayer"
        val subtitle = when {
            currentSong == null -> "点击打开播放界面"
            isPlaying -> "正在播放 · ${currentSong.artist}"
            else -> "已暂停 · ${currentSong.artist}"
        }

        val root = LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(argb(COLOR_BACKGROUND))
                            .build()
                    )
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setStart(dp(16f))
                            .setEnd(dp(16f))
                            .setTop(dp(16f))
                            .setBottom(dp(16f))
                            .build()
                    )
                    .build()
            )
            .addContent(
                LayoutElementBuilders.Column.Builder()
                    .setWidth(expand())
                    .setHeight(wrap())
                    .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                    .addContent(
                        LayoutElementBuilders.Text.Builder()
                            .setText("NeriPlayer")
                            .setMaxLines(1)
                            .setFontStyle(
                                LayoutElementBuilders.FontStyle.Builder()
                                    .setSize(sp(12f))
                                    .setColor(argb(COLOR_PRIMARY))
                                    .build()
                            )
                            .build()
                    )
                    .addContent(spacer(4f))
                    .addContent(
                        LayoutElementBuilders.Text.Builder()
                            .setText(title)
                            .setMaxLines(1)
                            .setOverflow(LayoutElementBuilders.TEXT_OVERFLOW_ELLIPSIZE)
                            .setFontStyle(
                                LayoutElementBuilders.FontStyle.Builder()
                                    .setSize(sp(16f))
                                    .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                                    .setColor(argb(COLOR_ON_SURFACE))
                                    .build()
                            )
                            .setModifiers(
                                ModifiersBuilders.Modifiers.Builder()
                                    .setClickable(launchAppClickable(context, WearRoutes.PLAYER, CLICK_OPEN_PLAYER))
                                    .build()
                            )
                            .build()
                    )
                    .addContent(spacer(2f))
                    .addContent(
                        LayoutElementBuilders.Text.Builder()
                            .setText(subtitle)
                            .setMaxLines(1)
                            .setOverflow(LayoutElementBuilders.TEXT_OVERFLOW_ELLIPSIZE)
                            .setFontStyle(
                                LayoutElementBuilders.FontStyle.Builder()
                                    .setSize(sp(12f))
                                    .setColor(argb(COLOR_ON_SURFACE_VARIANT))
                                    .build()
                            )
                            .build()
                    )
                    .addContent(spacer(10f))
                    .addContent(
                        LayoutElementBuilders.Row.Builder()
                            .setWidth(wrap())
                            .setHeight(wrap())
                            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                            .addContent(
                                pillButton(
                                    label = when {
                                        currentSong == null -> "打开"
                                        isPlaying -> "暂停"
                                        else -> "播放"
                                    },
                                    bgColor = COLOR_PRIMARY_CONTAINER,
                                    textColor = COLOR_ON_PRIMARY_CONTAINER,
                                    clickable = if (currentSong != null) {
                                        ModifiersBuilders.Clickable.Builder()
                                            .setId(CLICK_TOGGLE_PLAY)
                                            .setOnClick(ActionBuilders.LoadAction.Builder().build())
                                            .build()
                                    } else {
                                        launchAppClickable(context, WearRoutes.PLAYER, CLICK_OPEN_PLAYER)
                                    }
                                )
                            )
                            .addContent(
                                LayoutElementBuilders.Spacer.Builder()
                                    .setWidth(dp(8f))
                                    .build()
                            )
                            .addContent(
                                pillButton(
                                    label = "搜索",
                                    bgColor = COLOR_SURFACE_CONTAINER,
                                    textColor = COLOR_ON_SURFACE,
                                    clickable = launchAppClickable(context, WearRoutes.SEARCH, CLICK_OPEN_SEARCH)
                                )
                            )
                            .build()
                    )
                    .build()
            )
            .build()

        val timeline = TimelineBuilders.Timeline.Builder()
            .addTimelineEntry(
                TimelineBuilders.TimelineEntry.Builder()
                    .setLayout(
                        LayoutElementBuilders.Layout.Builder()
                            .setRoot(root)
                            .build()
                    )
                    .build()
            )
            .build()

        return TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setTileTimeline(timeline)
            .build()
    }

    @OptIn(ProtoLayoutExperimental::class)
    private fun pillButton(
        label: String,
        bgColor: Int,
        textColor: Int,
        clickable: ModifiersBuilders.Clickable
    ): LayoutElementBuilders.LayoutElement {
        return LayoutElementBuilders.Box.Builder()
            .setWidth(wrap())
            .setHeight(wrap())
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setClickable(clickable)
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(argb(bgColor))
                            .setCorner(
                                ModifiersBuilders.Corner.Builder()
                                    .setRadius(dp(18f))
                                    .build()
                            )
                            .build()
                    )
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setStart(dp(14f))
                            .setEnd(dp(14f))
                            .setTop(dp(8f))
                            .setBottom(dp(8f))
                            .build()
                    )
                    .build()
            )
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText(label)
                    .setMaxLines(1)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(sp(13f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_MEDIUM)
                            .setColor(argb(textColor))
                            .build()
                    )
                    .build()
            )
            .build()
    }

    private fun launchAppClickable(
        context: Context,
        route: String,
        id: String
    ): ModifiersBuilders.Clickable {
        val launchAction = ActionBuilders.LaunchAction.Builder()
            .setAndroidActivity(
                ActionBuilders.AndroidActivity.Builder()
                    .setPackageName(context.packageName)
                    .setClassName(MainActivity::class.java.name)
                    .addKeyToExtraMapping(
                        MainActivity.EXTRA_START_ROUTE,
                        ActionBuilders.AndroidStringExtra.Builder().setValue(route).build()
                    )
                    .build()
            )
            .build()
        return ModifiersBuilders.Clickable.Builder()
            .setId(id)
            .setOnClick(launchAction)
            .build()
    }

    private fun spacer(heightDp: Float): LayoutElementBuilders.Spacer =
        LayoutElementBuilders.Spacer.Builder().setHeight(dp(heightDp)).build()

    private companion object {
        const val RESOURCES_VERSION = "1"
        const val CLICK_TOGGLE_PLAY = "toggle_play"
        const val CLICK_OPEN_PLAYER = "open_player"
        const val CLICK_OPEN_SEARCH = "open_search"

        const val COLOR_BACKGROUND = 0xFF000000.toInt()
        const val COLOR_PRIMARY = 0xFF8CD6FF.toInt()
        const val COLOR_PRIMARY_CONTAINER = 0xFF004D69.toInt()
        const val COLOR_ON_PRIMARY_CONTAINER = 0xFFC8E9FF.toInt()
        const val COLOR_SURFACE_CONTAINER = 0xFF1B1F23.toInt()
        const val COLOR_ON_SURFACE = 0xFFE6E9EC.toInt()
        const val COLOR_ON_SURFACE_VARIANT = 0xFFAEB6BE.toInt()
    }
}
