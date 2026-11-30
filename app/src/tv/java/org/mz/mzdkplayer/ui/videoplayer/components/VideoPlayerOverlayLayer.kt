package org.mz.mzdkplayer.ui.videoplayer.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import org.mz.mzdkplayer.player.core.IMzPlayer
import org.mz.mzdkplayer.ui.common.PlayerStatusChip
import org.mz.mzdkplayer.viewmodel.VideoPlayerViewModel

@Composable
fun BoxScope.VideoPlayerOverlayLayer(
    videoPlayerViewModel: VideoPlayerViewModel,
    focusRequester: FocusRequester,
    videoPlayerState: VideoPlayerState,
    isPlaying: Boolean,
    pulseState: VideoPlayerPulseState,
    seekHold: SeekHoldState,
    player: IMzPlayer,
    mediaTitle: String,
    mediaDateText: String,
    statusChip: PlayerStatusChip,
    hasPreviousVideo: Boolean,
    hasNextVideo: Boolean,
    onPlayPause: () -> Unit,
    onPreviousVideo: () -> Unit,
    onNextVideo: () -> Unit
) {
    VideoPlayerOverlay(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .onFocusChanged {
                videoPlayerViewModel.conFocus = it.isFocused
            },
        focusRequester = focusRequester,
        state = videoPlayerState,
        isPlaying = isPlaying,
        centerButton = { VideoPlayerPulse(pulseState) },
        subtitles = { },
        controls = {
            VideoPlayerControls(
                isPlaying = isPlaying,
                seekHold = seekHold,
                player = player,
                state = videoPlayerState,
                title = mediaTitle,
                statusChip = statusChip,
                tertiaryText = mediaDateText,
                hasPreviousVideo = hasPreviousVideo,
                hasNextVideo = hasNextVideo,
                onPlayPause = onPlayPause,
                onPreviousVideo = onPreviousVideo,
                onNextVideo = onNextVideo,
                focusRequester = focusRequester
            )
        },
        atpFocus = videoPlayerViewModel.atpFocus
    )
}
