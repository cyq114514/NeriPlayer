package moe.ouom.neriplayer.wear.wiring

import android.content.Context
import java.io.File
import moe.ouom.neriplayer.data.local.media.source.LocalMediaCoverAccess
import moe.ouom.neriplayer.data.local.media.source.LocalMediaDownloadAccess
import moe.ouom.neriplayer.data.model.SongItem
import moe.ouom.neriplayer.data.model.download.DownloadLibraryEntry
import moe.ouom.neriplayer.data.model.download.DownloadLibrarySnapshot
import moe.ouom.neriplayer.data.model.download.DownloadedAudioMetadata
import moe.ouom.neriplayer.data.model.download.naming.ParsedManagedDownloadFileName

/**
 * 第一阶段手表端不支持离线下载与本地媒体扫描，
 * 本地媒体宿主绑定返回空实现，避免 :local 模块在扫描路径上因缺少绑定而抛异常。
 */
internal object WearEmptyDownloadSnapshot : DownloadLibrarySnapshot {
    override val audioEntries: List<DownloadLibraryEntry> = emptyList()
    override val audioEntriesByLookupKey: Map<String, DownloadLibraryEntry> = emptyMap()
    override val metadataEntriesByAudioName: Map<String, DownloadLibraryEntry> = emptyMap()
    override val metadataByAudioName: Map<String, DownloadedAudioMetadata> = emptyMap()
    override val coverEntriesByName: Map<String, DownloadLibraryEntry> = emptyMap()
    override val lyricEntriesByName: Map<String, DownloadLibraryEntry> = emptyMap()
    override val knownReferences: Set<String> = emptySet()
    override val rootEntriesComplete: Boolean = false
    override val sidecarEntriesComplete: Boolean = false
    override val pendingAudioEntries: List<DownloadLibraryEntry> = emptyList()
    override val pendingMetadataByAudioName: Map<String, DownloadedAudioMetadata> = emptyMap()
    override val metadataEntriesByCanonicalAudioName: Map<String, DownloadLibraryEntry> = emptyMap()
    override val metadataByCanonicalAudioName: Map<String, DownloadedAudioMetadata> = emptyMap()
    override val pendingMetadataByCanonicalAudioName: Map<String, DownloadedAudioMetadata> = emptyMap()
    override val metadataByDeclaredAudioName: Map<String, DownloadedAudioMetadata> = emptyMap()

    override fun metadataForAudioEntry(audio: DownloadLibraryEntry): DownloadedAudioMetadata? = null
}

internal class WearLocalMediaDownloads : LocalMediaDownloadAccess {
    override val snapshotCacheFileName: String = "wear-download-library-v1.json"

    override fun defaultRootDirectory(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "NeriPlayerWear")

    override fun configuredDirectoryUri(): String? = null
    override fun currentDownloadFileNameTemplate(): String? = null
    override fun cachedDownloadLibrarySnapshot(context: Context, restorePersisted: Boolean): DownloadLibrarySnapshot? = null

    override suspend fun buildDownloadLibrarySnapshot(
        context: Context,
        forceRefresh: Boolean
    ): DownloadLibrarySnapshot = WearEmptyDownloadSnapshot

    override fun peekDownloadedAudio(song: SongItem): DownloadLibraryEntry? = null
    override fun peekCoverReference(audio: DownloadLibraryEntry): String? = null
    override fun toPlayableUri(reference: String?): String? = null
    override fun isKnownManagedDownloadDocumentId(documentId: String, treeDocumentId: String?): Boolean = false
    override fun isManagedDownloadRelativePath(relativePath: String?, treeDocumentId: String?): Boolean = false
    override fun isLikelyManagedDownloadSong(context: Context, song: SongItem): Boolean = false
    override fun resolveManagedAudioDisplayName(context: Context, song: SongItem): String? = null
    override fun candidateFileNameTemplates(activeTemplate: String?): List<String> = emptyList()
    override fun parseBaseName(baseName: String, template: String?): ParsedManagedDownloadFileName? = null
}

internal object WearLocalMediaCovers : LocalMediaCoverAccess {
    override fun peekLocalCoverUri(song: SongItem): String? = null
    override fun getLocalCoverUri(
        context: Context,
        song: SongItem,
        resolveLocalMediaFallback: Boolean
    ): String? = null
}
