package moe.ouom.neriplayer.wear.data

data class WearQualityOption(val key: String, val label: String)

/** 网易云音质档位（与上游 PlaybackQualityOwner 支持的档位一致）。 */
internal val WEAR_QUALITY_OPTIONS = listOf(
    WearQualityOption("standard", "标准 (128kbps)"),
    WearQualityOption("higher", "较高 (192kbps)"),
    WearQualityOption("exhigh", "极高 (320kbps)"),
    WearQualityOption("lossless", "无损 (FLAC)"),
    WearQualityOption("hires", "Hi-Res"),
    WearQualityOption("jyeffect", "高清环绕声"),
    WearQualityOption("sky", "沉浸环绕声"),
    WearQualityOption("jymaster", "超清母带")
)

internal fun qualityLabelForKey(key: String?): String {
    return WEAR_QUALITY_OPTIONS.firstOrNull { it.key == key }?.label
        ?: key?.takeIf { it.isNotBlank() }
        ?: "极高 (320kbps)"
}

internal fun repeatModeLabel(mode: Int): String = when (mode) {
    1 -> "单曲循环"
    2 -> "列表循环"
    else -> "顺序播放"
}
