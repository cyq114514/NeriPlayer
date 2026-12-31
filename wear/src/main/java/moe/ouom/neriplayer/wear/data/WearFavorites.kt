package moe.ouom.neriplayer.wear.data

import android.content.Context
import moe.ouom.neriplayer.core.player.PlayerManager
import moe.ouom.neriplayer.data.local.playlist.system.FavoritesPlaylist
import moe.ouom.neriplayer.data.model.SongItem
import moe.ouom.neriplayer.data.model.playlist.LocalPlaylist
import moe.ouom.neriplayer.wear.wiring.WearContainer

/**
 * 手表端收藏（我喜欢的音乐）辅助工具：
 * 复用上游 FavoritesPlaylist 的系统歌单识别与歌曲身份匹配规则。
 */
object WearFavorites {
    fun isSongFavorited(
        playlists: List<LocalPlaylist>,
        song: SongItem?,
        context: Context? = null
    ): Boolean {
        if (song == null) return false
        val favorites = FavoritesPlaylist.firstOrNull(playlists, context) ?: return false
        return favorites.songs.any { FavoritesPlaylist.matchesSong(it, song) }
    }

    fun toggleCurrentSong() {
        PlayerManager.toggleCurrentFavorite()
    }

    suspend fun toggleSong(song: SongItem, context: Context? = null): Boolean {
        val repo = WearContainer.localPlaylistRepository
        repo.awaitInitialized()
        val currentlyFavorited = isSongFavorited(repo.playlists.value, song, context)
        return if (currentlyFavorited) {
            repo.removeFromFavorites(song)
            false
        } else {
            repo.addToFavorites(song)
            true
        }
    }
}
