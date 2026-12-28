package org.mz.mzdkplayer.ui.audioplayer.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.time.Duration.Companion.milliseconds

@Composable
internal fun AudioPlayerProgressBar(
    currentPositionProvider: () -> Long,
    durationMs: Long,
    onStep: (Int) -> Unit,
    onTogglePlayback: () -> Unit
) {
    val elapsed = currentPositionProvider().coerceAtLeast(0L)
    val position = if (durationMs > 0) elapsed.coerceAtMost(durationMs) else elapsed
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AudioPlayerControllerText(formatTime(position))
        AudioPlayerControllerIndicator(
            progress = if (durationMs > 0) position.toFloat() / durationMs else 0f,
            onStep = onStep,
            onTogglePlayback = onTogglePlayback,
            modifier = Modifier.weight(1f)
        )
        AudioPlayerControllerText(if (durationMs > 0) "−" + formatTime(durationMs - position) else "--:--")
    }
}

private fun formatTime(ms: Long): String = ms.milliseconds.toComponents { h, m, s, _ ->
    val hours = if (h > 0) "$h:" else ""
    hours + m.toString().padStart(2, '0') + ":" + s.toString().padStart(2, '0')
}
