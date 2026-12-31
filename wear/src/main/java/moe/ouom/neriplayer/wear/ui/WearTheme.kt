package moe.ouom.neriplayer.wear.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

/**
 * 手表 OLED 省电深色配色：纯黑背景 + 柔和冰蓝主色 + 清晰层次容器色，
 * 兼顾圆屏与方屏在户外和弱光下的可读性。
 */
private val NeriWearColorScheme = ColorScheme(
    primary = Color(0xFF8CD6FF),
    onPrimary = Color(0xFF003549),
    primaryContainer = Color(0xFF004D69),
    onPrimaryContainer = Color(0xFFC8E9FF),
    secondary = Color(0xFFB7C9D8),
    onSecondary = Color(0xFF22333E),
    secondaryContainer = Color(0xFF384955),
    onSecondaryContainer = Color(0xFFD3E5F5),
    tertiary = Color(0xFFD3BFE8),
    onTertiary = Color(0xFF38294B),
    background = Color.Black,
    onBackground = Color(0xFFE6E9EC),
    surfaceContainerLow = Color(0xFF121518),
    surfaceContainer = Color(0xFF1B1F23),
    surfaceContainerHigh = Color(0xFF252A30),
    onSurface = Color(0xFFE6E9EC),
    onSurfaceVariant = Color(0xFFAEB6BE),
    outline = Color(0xFF5D666F),
    outlineVariant = Color(0xFF32383E),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

@Composable
fun WearTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NeriWearColorScheme,
        content = content
    )
}
