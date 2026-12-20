package org.mz.mzdkplayer.ui.videoplayer.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusRequester
import org.mz.mzdkplayer.player.core.IMzPlayer
import org.mz.mzdkplayer.player.core.MzVideoTrack
import org.mz.mzdkplayer.ui.common.PlayerStatusChip

@Composable
fun AnimatedVisibilityScope.VideoPlayerControls(
    isPlaying: Boolean,
    seekHold: SeekHoldState,
    player: IMzPlayer,
    state: VideoPlayerState,
    title: String,
    statusChip: PlayerStatusChip,
    fileDate: String,
    track: MzVideoTrack?,
    playbackSpeed: Float,
    hasPreviousVideo: Boolean,
    hasNextVideo: Boolean,
    onPlayPause: () -> Unit,
    onPreviousVideo: () -> Unit,
    onNextVideo: () -> Unit,
    focusRequester: FocusRequester
) {
    VideoPlayerMainFrame(
        mediaTitle = { VideoPlayerMediaTitle(title, statusChip.text, isPlaying, fileDate, track) },
        playbackControls = {
            VideoPlayerSeeker(state, player, seekHold, focusRequester, playbackSpeed) {
                VideoPlayerTransportControls(
                    state = state,
                    isPlaying = isPlaying,
                    hasPrevious = hasPreviousVideo,
                    hasNext = hasNextVideo,
                    onPlayPause = onPlayPause,
                    onPrevious = onPreviousVideo,
                    onNext = onNextVideo
                )
            }
        }
    )
}
