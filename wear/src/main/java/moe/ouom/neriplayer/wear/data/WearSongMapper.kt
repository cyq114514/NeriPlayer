package moe.ouom.neriplayer.wear.data

import moe.ouom.neriplayer.data.model.SongItem
import moe.ouom.neriplayer.data.model.bilibili.search.SearchVideoItem
import moe.ouom.neriplayer.data.model.music.SongSearchInfo
import moe.ouom.neriplayer.platform.bilibili.playback.resolver.buildBiliSongAlbum

internal fun normalizeCoverUrl(url: String?): String? {
    return url?.trim()
        ?.replaceFirst("http://", "https://")
        ?.takeIf { it.isNotEmpty() }
}

/** B 站搜索结果 → 播放器通用歌曲模型（与上游 ExploreViewModel 的映射保持一致）。 */
internal fun SearchVideoItem.toWearSongItem(): SongItem {
    return SongItem(
        id = aid,
        name = titlePlain.ifBlank { titleHtml },
        artist = author,
        album = buildBiliSongAlbum(bvid = bvid),
        albumId = 0L,
        durationMs = durationSec.coerceAtLeast(0).toLong() * 1000L,
        coverUrl = normalizeCoverUrl(coverUrl),
        channelId = "bilibili",
        audioId = aid.toString()
    )
}

/** 网易云搜索结果 → 播放器通用歌曲模型。 */
internal fun SongSearchInfo.toWearSongItem(): SongItem {
    val numericId = id.trim().toLongOrNull() ?: 0L
    return SongItem(
        id = numericId,
        name = songName,
        artist = singer,
        album = albumName.orEmpty(),
        albumId = 0L,
        durationMs = parseDurationToMs(duration),
        coverUrl = normalizeCoverUrl(coverUrl),
        channelId = "netease",
        audioId = id.trim()
    )
}

internal fun wearSourceLabel(channelId: String?, album: String): String {
    val normalizedChannel = channelId?.lowercase().orEmpty()
    return when {
        normalizedChannel == "bilibili" -> "B站"
        normalizedChannel == "netease" -> "网易云"
        album.startsWith("Netease", ignoreCase = true) -> "网易云"
        else -> "本地"
    }
}
