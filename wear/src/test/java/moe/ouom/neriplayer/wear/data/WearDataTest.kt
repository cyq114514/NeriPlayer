package moe.ouom.neriplayer.wear.data

import moe.ouom.neriplayer.data.model.bilibili.search.SearchVideoItem
import moe.ouom.neriplayer.data.model.music.MusicPlatform
import moe.ouom.neriplayer.data.model.music.SongSearchInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WearFormattersTest {
    @Test
    fun formatsDurationsBelowOneHour() {
        assertEquals("0:00", formatDurationMs(0L))
        assertEquals("0:59", formatDurationMs(59_999L))
        assertEquals("1:01", formatDurationMs(61_500L))
        assertEquals("45:00", formatDurationMs(45L * 60_000L))
    }

    @Test
    fun formatsDurationsOverOneHour() {
        assertEquals("1:00:00", formatDurationMs(3_600_000L))
        assertEquals("1:02:03", formatDurationMs(3_723_000L))
    }

    @Test
    fun negativeDurationFallsBackToZero() {
        assertEquals("0:00", formatDurationMs(-5_000L))
    }

    @Test
    fun parsesMinuteAndHourDurations() {
        assertEquals(225_000L, parseDurationToMs("3:45"))
        assertEquals(3_723_000L, parseDurationToMs("01:02:03"))
        assertEquals(12_000L, parseDurationToMs(" 12 "))
    }

    @Test
    fun rejectsMalformedDurations() {
        assertEquals(0L, parseDurationToMs(""))
        assertEquals(0L, parseDurationToMs("abc"))
        assertEquals(0L, parseDurationToMs("1:75"))
        assertEquals(0L, parseDurationToMs("1:2:3:4"))
        assertEquals(0L, parseDurationToMs("-1:20"))
    }
}

class WearSongMapperTest {
    @Test
    fun mapsBilibiliSearchItemToPlayableSong() {
        val item = SearchVideoItem(
            aid = 114514L,
            bvid = "BV1xx411c7mD",
            titleHtml = "<em>测试歌曲</em>",
            titlePlain = "测试歌曲",
            author = "测试歌手",
            mid = 1L,
            coverUrl = "http://i0.hdslb.com/cover.jpg",
            durationSec = 200,
            play = 1000L,
            pubdate = 0L
        )

        val song = item.toWearSongItem()

        assertEquals(114514L, song.id)
        assertEquals("测试歌曲", song.name)
        assertEquals("测试歌手", song.artist)
        assertEquals(200_000L, song.durationMs)
        assertEquals("https://i0.hdslb.com/cover.jpg", song.coverUrl)
        assertEquals("bilibili", song.channelId)
        assertEquals("114514", song.audioId)
        assertTrue(song.album.contains("BV1xx411c7mD"))
    }

    @Test
    fun mapsNeteaseSearchItemToPlayableSong() {
        val item = SongSearchInfo(
            id = "186016",
            songName = "晴天",
            singer = "周杰伦",
            duration = "04:29",
            source = MusicPlatform.CLOUD_MUSIC,
            albumName = "叶惠美",
            coverUrl = "http://p1.music.126.net/cover.jpg"
        )

        val song = item.toWearSongItem()

        assertEquals(186016L, song.id)
        assertEquals("晴天", song.name)
        assertEquals("周杰伦", song.artist)
        assertEquals("叶惠美", song.album)
        assertEquals(269_000L, song.durationMs)
        assertEquals("https://p1.music.126.net/cover.jpg", song.coverUrl)
        assertEquals("netease", song.channelId)
        assertEquals("186016", song.audioId)
    }

    @Test
    fun nonNumericNeteaseIdFallsBackToZeroAndNullCoverStaysNull() {
        val item = SongSearchInfo(
            id = "not-a-number",
            songName = "测试",
            singer = "歌手",
            duration = "bad",
            source = MusicPlatform.CLOUD_MUSIC,
            albumName = null,
            coverUrl = "   "
        )

        val song = item.toWearSongItem()

        assertEquals(0L, song.id)
        assertEquals(0L, song.durationMs)
        assertNull(song.coverUrl)
        assertEquals("", song.album)
        assertEquals("not-a-number", song.audioId)
    }

    @Test
    fun resolvesSourceLabels() {
        assertEquals("B站", wearSourceLabel("bilibili", "Bilibili|1|BV1"))
        assertEquals("网易云", wearSourceLabel("netease", "叶惠美"))
        assertEquals("网易云", wearSourceLabel(null, "Netease叶惠美"))
        assertEquals("本地", wearSourceLabel(null, "本地专辑"))
    }
}

class WearQualityOptionsTest {
    @Test
    fun resolvesKnownAndUnknownQualityLabels() {
        assertEquals("无损 (FLAC)", qualityLabelForKey("lossless"))
        assertEquals("极高 (320kbps)", qualityLabelForKey(null))
        assertEquals("custom", qualityLabelForKey("custom"))
        assertEquals(8, WEAR_QUALITY_OPTIONS.size)
    }

    @Test
    fun resolvesRepeatModeLabels() {
        assertEquals("顺序播放", repeatModeLabel(0))
        assertEquals("单曲循环", repeatModeLabel(1))
        assertEquals("列表循环", repeatModeLabel(2))
    }
}

class WearSearchHistoryLogicTest {
    @Test
    fun addsDeduplicatesAndRespectsLimit() {
        var list = emptyList<String>()
        list = WearSearchHistoryLogic.addKeyword(list, "  周杰伦  ", limit = 3)
        list = WearSearchHistoryLogic.addKeyword(list, "Clannad", limit = 3)
        list = WearSearchHistoryLogic.addKeyword(list, "YOASOBI", limit = 3)
        list = WearSearchHistoryLogic.addKeyword(list, "clannad", limit = 3)
        assertEquals(listOf("clannad", "YOASOBI", "周杰伦"), list)

        list = WearSearchHistoryLogic.addKeyword(list, "米津玄师", limit = 3)
        assertEquals(listOf("米津玄师", "clannad", "YOASOBI"), list)
    }

    @Test
    fun ignoresBlankAndRoundTripsJson() {
        val initial = listOf("晴天", "团子大家族")
        assertEquals(initial, WearSearchHistoryLogic.addKeyword(initial, "   "))
        val encoded = WearSearchHistoryLogic.encode(initial)
        assertEquals(initial, WearSearchHistoryLogic.decode(encoded))
        assertEquals(listOf("团子大家族"), WearSearchHistoryLogic.removeKeyword(initial, "晴天"))
        assertEquals(emptyList<String>(), WearSearchHistoryLogic.decode("not-json"))
    }
}

class WearCloudPlaylistsTest {
    @Test
    fun parsesNeteaseUserPlaylistsAndDetail() {
        val listRaw = """
            {
              "code": 200,
              "playlist": [
                {"id": 1001, "name": "夜间听歌", "trackCount": 42, "coverImgUrl": ""},
                {"id": 0, "name": "无效歌单", "trackCount": 1}
              ]
            }
        """.trimIndent()

        val summaries = parseWearNeteaseUserPlaylists(listRaw)
        assertEquals(1, summaries.size)
        assertEquals(1001L, summaries[0].id)
        assertEquals("夜间听歌", summaries[0].name)
        assertEquals(42, summaries[0].trackCount)
        assertNull(summaries[0].coverUrl)
        assertEquals(WearCloudPlatform.NETEASE, summaries[0].platform)

        val detailRaw = """
            {
              "code": 200,
              "playlist": {
                "id": 1001,
                "name": "夜间听歌",
                "tracks": [
                  {
                    "id": 186016,
                    "name": "晴天",
                    "ar": [{"id": 6452, "name": "周杰伦"}],
                    "al": {"id": 18905, "name": "叶惠美", "picUrl": ""},
                    "dt": 269000
                  }
                ],
                "trackIds": [{"id": 186016}, {"id": 186017}]
              }
            }
        """.trimIndent()

        val parsed = parseWearNeteasePlaylistDetail(detailRaw)
        assertEquals("夜间听歌", parsed.name)
        assertEquals(listOf(186016L, 186017L), parsed.trackIds)
        assertEquals(1, parsed.tracks.size)
        assertEquals("晴天", parsed.tracks[0].name)
        assertEquals("周杰伦", parsed.tracks[0].artist)
        assertEquals("Netease叶惠美", parsed.tracks[0].album)
        assertNull(parsed.tracks[0].coverUrl)
    }

    @Test
    fun mapsBiliFavFolderAndFiltersInvalidItems() {
        val folder = moe.ouom.neriplayer.data.model.bilibili.collection.FavFolder(
            mediaId = 999L,
            fid = 12L,
            mid = 345L,
            title = "动画 OST",
            coverUrl = "",
            intro = "",
            count = 15,
            likeCount = null,
            playCount = null,
            collectCount = null
        )
        val summary = folder.toWearCloudPlaylistSummary()
        assertEquals(999L, summary?.id)
        assertEquals("动画 OST", summary?.name)
        assertEquals(15, summary?.trackCount)
        assertNull(summary?.coverUrl)

        val valid = moe.ouom.neriplayer.data.model.bilibili.collection.FavResourceItem(
            type = 2,
            id = 777L,
            bvid = "BV1AB411c7mD",
            title = "だんご大家族",
            coverUrl = "",
            intro = "",
            durationSec = 272,
            upperMid = 1L,
            upperName = "Key",
            play = null,
            danmaku = null,
            favTime = null
        )
        val invalid = valid.copy(title = "已失效视频")

        val song = valid.toWearSongItemOrNull()
        assertEquals(777L, song?.id)
        assertEquals("だんご大家族", song?.name)
        assertEquals(272_000L, song?.durationMs)
        assertEquals("bilibili", song?.channelId)
        assertTrue(song?.album?.contains("BV1AB411c7mD") == true)
        assertNull(invalid.toWearSongItemOrNull())
    }
}
