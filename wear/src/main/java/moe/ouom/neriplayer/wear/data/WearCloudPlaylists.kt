package moe.ouom.neriplayer.wear.data

import moe.ouom.neriplayer.data.model.SongItem
import moe.ouom.neriplayer.data.model.bilibili.collection.FavFolder
import moe.ouom.neriplayer.data.model.bilibili.collection.FavResourceItem
import moe.ouom.neriplayer.platform.bilibili.playback.resolver.buildBiliSongAlbum
import org.json.JSONArray
import org.json.JSONObject

enum class WearCloudPlatform(val id: String, val label: String) {
    NETEASE("netease", "网易云"),
    BILIBILI("bilibili", "B站");

    companion object {
        fun fromId(id: String?): WearCloudPlatform? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

data class WearCloudPlaylistSummary(
    val platform: WearCloudPlatform,
    val id: Long,
    val name: String,
    val trackCount: Int,
    val coverUrl: String? = null
)

internal data class WearNeteasePlaylistDetailParsed(
    val name: String,
    val tracks: List<SongItem>,
    val trackIds: List<Long>
)

/** 解析网易云用户歌单列表 JSON。 */
internal fun parseWearNeteaseUserPlaylists(raw: String): List<WearCloudPlaylistSummary> {
    val root = JSONObject(raw)
    if (root.optInt("code", -1) != 200) return emptyList()
    val array = root.optJSONArray("playlist") ?: return emptyList()
    return buildList {
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optLong("id", 0L)
            val name = item.optString("name", "").trim()
            if (id == 0L || name.isEmpty()) continue
            add(
                WearCloudPlaylistSummary(
                    platform = WearCloudPlatform.NETEASE,
                    id = id,
                    name = name,
                    trackCount = item.optInt("trackCount", 0).coerceAtLeast(0),
                    coverUrl = normalizeCoverUrl(item.optString("coverImgUrl", ""))
                )
            )
        }
    }
}

/** 解析网易云歌单详情 JSON，同时提取 tracks 与完整 trackIds 以便按需补拉。 */
internal fun parseWearNeteasePlaylistDetail(raw: String): WearNeteasePlaylistDetailParsed {
    val root = JSONObject(raw)
    val code = root.optInt("code", -1)
    require(code == 200) { "网易云歌单接口返回错误码: $code" }
    val playlist = root.optJSONObject("playlist") ?: error("歌单详情数据缺失")
    val name = playlist.optString("name", "").trim()
    val tracks = parseWearNeteaseTrackArray(playlist.optJSONArray("tracks"))
    val trackIds = buildList {
        val idsArray = playlist.optJSONArray("trackIds")
        if (idsArray != null) {
            for (index in 0 until idsArray.length()) {
                val id = idsArray.optJSONObject(index)?.optLong("id", 0L) ?: 0L
                if (id != 0L) add(id)
            }
        }
    }
    return WearNeteasePlaylistDetailParsed(
        name = name,
        tracks = tracks,
        trackIds = trackIds
    )
}

/** 解析网易云歌曲批量详情 JSON。 */
internal fun parseWearNeteaseSongsDetail(raw: String): List<SongItem> {
    val root = JSONObject(raw)
    if (root.optInt("code", -1) != 200) return emptyList()
    return parseWearNeteaseTrackArray(root.optJSONArray("songs"))
}

private fun parseWearNeteaseTrackArray(array: JSONArray?): List<SongItem> {
    if (array == null) return emptyList()
    return buildList {
        for (index in 0 until array.length()) {
            val track = array.optJSONObject(index) ?: continue
            val id = track.optLong("id", 0L)
            val name = track.optString("name", "").trim()
            if (id == 0L || name.isEmpty()) continue
            val artists = buildList {
                val ar = track.optJSONArray("ar") ?: track.optJSONArray("artists")
                if (ar != null) {
                    for (artistIndex in 0 until ar.length()) {
                        val artistName = ar.optJSONObject(artistIndex)?.optString("name", "")?.trim().orEmpty()
                        if (artistName.isNotEmpty()) add(artistName)
                    }
                }
            }.joinToString(" / ")
            val albumObj = track.optJSONObject("al") ?: track.optJSONObject("album")
            val albumName = albumObj?.optString("name", "").orEmpty()
            val albumId = albumObj?.optLong("id", 0L) ?: 0L
            val cover = normalizeCoverUrl(albumObj?.optString("picUrl", ""))
            val durationMs = track.optLong("dt", track.optLong("duration", 0L)).coerceAtLeast(0L)
            add(
                SongItem(
                    id = id,
                    name = name,
                    artist = artists,
                    album = "Netease$albumName",
                    albumId = albumId,
                    durationMs = durationMs,
                    coverUrl = cover,
                    originalCoverUrl = cover,
                    channelId = "netease",
                    audioId = id.toString()
                )
            )
        }
    }
}

/** B 站收藏夹摘要 → 手表云端歌单摘要。 */
internal fun FavFolder.toWearCloudPlaylistSummary(): WearCloudPlaylistSummary? {
    if (mediaId == 0L || title.isBlank()) return null
    return WearCloudPlaylistSummary(
        platform = WearCloudPlatform.BILIBILI,
        id = mediaId,
        name = title.trim(),
        trackCount = count.coerceAtLeast(0),
        coverUrl = normalizeCoverUrl(coverUrl)
    )
}

/** B 站收藏夹视频条目 → 播放器通用歌曲模型（过滤失效稿件与非视频类型）。 */
internal fun FavResourceItem.toWearSongItemOrNull(): SongItem? {
    val cleanBvid = bvid?.trim().orEmpty()
    if (id == 0L || cleanBvid.isEmpty() || title.isBlank()) return null
    if (title == "已失效视频") return null
    val cover = normalizeCoverUrl(coverUrl)
    return SongItem(
        id = id,
        name = title.trim(),
        artist = upperName.trim(),
        album = buildBiliSongAlbum(bvid = cleanBvid),
        albumId = 0L,
        durationMs = durationSec.coerceAtLeast(0).toLong() * 1000L,
        coverUrl = cover,
        originalCoverUrl = cover,
        channelId = "bilibili",
        audioId = id.toString()
    )
}
