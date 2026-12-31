package org.mz.mzdkplayer.ui.audioplayer.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.time.Duration.Companion.seconds

@Composable
internal fun AudioPlayerProgressBar(
    currentPositionProvider: () -> Long,
    durationMs: Long,
    onStep: (Int) -> Unit,
    onTogglePlayback: () -> Unit
) {
    val position = {
        currentPositionProvider().coerceIn(0L, if (durationMs > 0) durationMs else Long.MAX_VALUE)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AudioTime { position() }
        AudioPlayerControllerIndicator(
            progress = { if (durationMs > 0) position().toFloat() / durationMs else 0f },
            onStep = onStep,
            onTogglePlayback = onTogglePlayback,
            modifier = Modifier.weight(1f)
        )
        if (durationMs > 0) {
            AudioTime(prefix = "−") { durationMs - position() }
        } else {
            AudioPlayerControllerText("--:--")
        }
    }
}

// 进度条在绘制时读毫秒，左右两处文字只在各自的整秒变化时更新。
@Composable
private fun AudioTime(prefix: String = "", timeMs: () -> Long) {
    val seconds by remember(timeMs) { computedStateOf { timeMs() / 1000 } }
    AudioPlayerControllerText(prefix + formatTime(seconds))
}

private fun formatTime(value: Long): String = value.seconds.toComponents { h, m, s, _ ->
    val hours = if (h > 0) "$h:" else ""
    hours + m.toString().padStart(2, '0') + ":" + s.toString().padStart(2, '0')
}
