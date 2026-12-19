package moe.ouom.neriplayer.wear.data

import java.util.Locale

/** 毫秒时长格式化为 m:ss（超过一小时输出 h:mm:ss）。 */
internal fun formatDurationMs(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
    }
}

/** 解析 "mm:ss" 或 "h:mm:ss" 形式的时长文本，非法输入返回 0。 */
internal fun parseDurationToMs(text: String): Long {
    val parts = text.trim().split(':')
    if (parts.isEmpty() || parts.size > 3) return 0L
    val numbers = parts.map { it.trim().toLongOrNull() ?: return 0L }
    if (numbers.any { it < 0L }) return 0L
    return when (numbers.size) {
        1 -> numbers[0] * 1000L
        2 -> {
            val (minutes, seconds) = numbers
            if (seconds >= 60L) return 0L
            (minutes * 60L + seconds) * 1000L
        }
        else -> {
            val (hours, minutes, seconds) = numbers
            if (minutes >= 60L || seconds >= 60L) return 0L
            (hours * 3600L + minutes * 60L + seconds) * 1000L
        }
    }
}
