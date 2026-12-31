package moe.ouom.neriplayer.wear.ui

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import kotlin.math.roundToInt

/**
 * 独立音量调节页：支持表冠（Rotary）旋转步进调音量与 +/- 按钮控制。
 */
@Composable
fun VolumeScreen() {
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val maxVolume = remember(audioManager) {
        (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
    }
    var currentVolume by remember(audioManager) {
        mutableIntStateOf(
            audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC)?.coerceIn(0, maxVolume) ?: 0
        )
    }
    val focusRequester = remember { FocusRequester() }

    val applyVolumeDelta: (Int) -> Unit = { delta ->
        val next = (currentVolume + delta).coerceIn(0, maxVolume)
        if (next != currentVolume) {
            runCatching {
                audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
            }
            currentVolume = next
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val percent = ((currentVolume.toFloat() / maxVolume.toFloat()) * 100f).roundToInt().coerceIn(0, 100)

    AppScaffold {
        ScreenScaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("wear_volume")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .onRotaryScrollEvent { event ->
                        val delta = if (event.verticalScrollPixels > 0f) 1 else -1
                        applyVolumeDelta(delta)
                        true
                    }
                    .focusRequester(focusRequester)
                    .focusable()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "媒体音量",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("volume_percent")
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "$currentVolume / $maxVolume · 可旋转表冠",
                    style = MaterialTheme.typography.bodyExtraSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledIconButton(
                        onClick = { applyVolumeDelta(-1) },
                        enabled = currentVolume > 0,
                        modifier = Modifier.testTag("volume_down")
                    ) {
                        Text(text = "−", style = MaterialTheme.typography.titleMedium)
                    }
                    FilledIconButton(
                        onClick = { applyVolumeDelta(1) },
                        enabled = currentVolume < maxVolume,
                        modifier = Modifier.testTag("volume_up")
                    ) {
                        Text(text = "+", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}
