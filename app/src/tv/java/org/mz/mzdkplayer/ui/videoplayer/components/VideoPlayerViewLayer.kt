


package org.mz.mzdkplayer.ui.videoplayer.components

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import com.kuaishou.akdanmaku.ui.DanmakuPlayer
import org.mz.mzdkplayer.player.core.IMzPlayer
import org.mz.mzdkplayer.common.SubtitleView

@OptIn(UnstableApi::class)
@Composable
fun BoxScope.VideoPlayerViewLayer(
    player: IMzPlayer,
    isCusSubtitleViewVis: Boolean,
    useVlc: Boolean,
    currentCueGroup: () -> CueGroup?,
    subtitleFontSize: Float,
    customSubtitleStyle: TextStyle,
    subBottomPadding: Float,
    subBgColor: Long,
    forcePgsCenter: Boolean,
    mDanmakuPlayer: DanmakuPlayer
) {
    var videoSizePx by remember(player) { mutableStateOf(IntSize.Zero) }
    // 播放器底层渲染
    player.PlayerView(modifier = Modifier
        .align(Alignment.Center)
        .onSizeChanged { videoSizePx = it })

    // 自定义字幕层
    if (isCusSubtitleViewVis && (!useVlc || currentCueGroup() != null)) {
        VideoPlayerSubtitleLayer(
            player = player,
            currentCueGroup = currentCueGroup,
            subtitleFontSize = subtitleFontSize,
            customSubtitleStyle = customSubtitleStyle,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(
                    if (subBottomPadding >= 0f) Modifier.padding(bottom = subBottomPadding.dp)
                    else Modifier.offset(y = (-subBottomPadding).dp)
                ),
            videoSizePx = { videoSizePx },
            backgroundColor = Color(subBgColor),
            forcePgsCenter = forcePgsCenter
        )
    }

    // 弹幕层
    AkDanmakuPlayer(
        modifier = Modifier
            .fillMaxSize()
            .align(Alignment.TopCenter),
        danmakuPlayer = mDanmakuPlayer
    )
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPlayerSubtitleLayer(
    player: IMzPlayer,
    currentCueGroup: () -> CueGroup?,
    subtitleFontSize: Float,
    customSubtitleStyle: TextStyle,
    modifier: Modifier,
    videoSizePx: () -> IntSize,
    backgroundColor: Color,
    forcePgsCenter: Boolean
) {
    val density = LocalDensity.current.density
    val (width, height) = videoSizePx()
    SubtitleView(
        cueGroup = currentCueGroup(),
        subtitleFontSize = subtitleFontSize,
        subtitleStyle = customSubtitleStyle,
        modifier = modifier,
        videoSizeDp = IntSize((width / density).toInt(), (height / density).toInt()),
        backgroundColor = backgroundColor,
        sourceVideoHeight = player.videoHeight,
        sourceVideoWidth = player.videoWidth,
        forcePGSCenter = forcePgsCenter
    )
}
