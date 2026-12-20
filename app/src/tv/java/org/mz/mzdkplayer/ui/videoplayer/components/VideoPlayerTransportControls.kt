package org.mz.mzdkplayer.ui.videoplayer.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.mz.mzdkplayer.R

/** 保留首尾换集键的焦点和点击提示，只在未聚焦时降低图标亮度。 */
@Composable
fun VideoPlayerTransportControls(
    state: VideoPlayerState,
    isPlaying: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(22.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VideoPlayerControlsIcon(
            icon = painterResource(R.drawable.player_skip_previous),
            label = stringResource(R.string.ui_label_previous_video),
            state = state,
            available = hasPrevious,
            onClick = onPrevious
        )
        VideoPlayerControlsIcon(
            icon = painterResource(
                if (isPlaying) R.drawable.player_pause else R.drawable.player_play
            ),
            label = stringResource(if (isPlaying) R.string.ui_label_pause else R.string.ui_label_play),
            state = state,
            primary = true,
            onClick = onPlayPause
        )
        VideoPlayerControlsIcon(
            icon = painterResource(R.drawable.player_skip_next),
            label = stringResource(R.string.ui_label_next_video),
            state = state,
            available = hasNext,
            onClick = onNext
        )
    }
}
