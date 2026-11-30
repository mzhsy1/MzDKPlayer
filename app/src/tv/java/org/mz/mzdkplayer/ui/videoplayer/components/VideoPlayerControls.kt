package org.mz.mzdkplayer.ui.videoplayer.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import org.mz.mzdkplayer.player.core.IMzPlayer
import org.mz.mzdkplayer.ui.common.PlayerStatusChip

@Composable
fun VideoPlayerControls(
    isPlaying: Boolean,
    seekHold: SeekHoldState,
    player: IMzPlayer,
    state: VideoPlayerState,
    title: String, 
    statusChip: PlayerStatusChip, 
    tertiaryText: String,
    hasPreviousVideo: Boolean,
    hasNextVideo: Boolean,
    onPlayPause: () -> Unit,
    onPreviousVideo: () -> Unit,
    onNextVideo: () -> Unit,
    focusRequester: FocusRequester = remember { FocusRequester() }
)
{
    // 构建主框架
    VideoPlayerMainFrame(
        mediaTitle = {
            // 媒体标题区域
            VideoPlayerMediaTitle(
                title = title,
                statusChip = statusChip,
                tertiaryText = tertiaryText,
                type = VideoPlayerMediaTitleType.DEFAULT
            )
        },
        mediaActions = {
            // 媒体操作按钮已移至统一设置面板
        },
        seeker = {
            // 进度条区域（只负责显示；左右键的长按加速统一由播放页的 D-Pad 处理）
            VideoPlayerSeeker(
                state = state,
                isPlaying = isPlaying,
                player = player,
                seekHold = seekHold,
                focusRequester = focusRequester
            )
        },
        transportControls = {
            VideoPlayerTransportControls(
                state = state,
                isPlaying = isPlaying,
                hasPrevious = hasPreviousVideo,
                hasNext = hasNextVideo,
                onPlayPause = onPlayPause,
                onPrevious = onPreviousVideo,
                onNext = onNextVideo
            )
        },
        more = null // 更多按钮 (未实现)
    )
}
