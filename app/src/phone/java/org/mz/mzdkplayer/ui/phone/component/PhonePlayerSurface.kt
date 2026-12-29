package org.mz.mzdkplayer.ui.phone.component

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import com.kuaishou.akdanmaku.ui.DanmakuPlayer
import com.kuaishou.akdanmaku.ui.DanmakuView
import org.mz.mzdkplayer.common.SubtitleView
import org.mz.mzdkplayer.player.core.IMzPlayer

/**
 * 手机端播放页的**渲染层**：视频画面 → 自定义字幕 → 弹幕，三层叠在一起。
 *
 * 与电视端 `VideoPlayerViewLayer` 的分工一致，差别只在手机端不做「取视频容器尺寸兜底 PGS 定位」
 * 之外的事（电视端那套 `IntSize` 计算两边共用同一份 `SubtitleView`）。
 *
 * 使用 VLC 时，仅 M2TS 的外挂文本走自定义字幕层，其他字幕由 VLC 渲染。
 */
@OptIn(UnstableApi::class)
@Composable
internal fun PhonePlayerSurface(
    player: IMzPlayer,
    useVlc: Boolean,
    cueGroup: CueGroup?,
    subtitleFontSize: Float,
    subtitleStyle: TextStyle,
    subBottomPadding: Float,
    subBgColor: Long,
    forcePgsCenter: Boolean,
    showCustomSubtitle: Boolean,
    danmakuPlayer: DanmakuPlayer,
    modifier: Modifier = Modifier,
) {
    // PGS / 位图字幕要靠「容器尺寸 + 视频源尺寸」算实际画面矩形，尺寸变化时重新量一次
    var surfaceSizePx by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current.density
    val surfaceSizeDp = with(density) {
        IntSize(
            width = (surfaceSizePx.width / density).toInt(),
            height = (surfaceSizePx.height / density).toInt(),
        )
    }

    Box(modifier = modifier) {
        player.PlayerView(
            Modifier
                .align(Alignment.Center)
                .fillMaxSize()
                .onSizeChanged { surfaceSizePx = it }
        )

        if (showCustomSubtitle && (!useVlc || cueGroup != null)) {
            SubtitleView(
                cueGroup = cueGroup,
                subtitleFontSize = subtitleFontSize,
                subtitleStyle = subtitleStyle,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .then(
                        if (subBottomPadding >= 0f) {
                            Modifier.padding(bottom = subBottomPadding.dp)
                        } else {
                            Modifier.offset(y = (-subBottomPadding).dp)
                        }
                    ),
                videoSizeDp = surfaceSizeDp,
                backgroundColor = Color(subBgColor),
                sourceVideoHeight = player.videoHeight,
                sourceVideoWidth = player.videoWidth,
                forcePGSCenter = forcePgsCenter,
            )
        }

        PhoneDanmakuView(
            danmakuPlayer = danmakuPlayer,
            modifier = Modifier
                .fillMaxSize()
                .align(Alignment.TopCenter),
        )
    }
}

/**
 * 弹幕层：快手 `akdanmaku` 的 `DanmakuView` 包成 Compose。
 *
 * 和电视端一样只绑定视图，播放器由 rememberDanmakuPlayer 统一释放。
 */
@Composable
private fun PhoneDanmakuView(
    danmakuPlayer: DanmakuPlayer?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var danmakuView: DanmakuView? by remember { mutableStateOf(null) }

    LaunchedEffect(danmakuPlayer) {
        danmakuView?.let { danmakuPlayer?.bindView(it) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                DanmakuView(context).also { danmakuView = it }
            },
        )
    }
}
