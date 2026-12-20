package org.mz.mzdkplayer.ui.videoplayer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Text
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.ui.common.asDisplayString
import org.mz.mzdkplayer.ui.screen.common.LoadingScreen
import org.mz.mzdkplayer.ui.screen.common.TwoArcLoading
import org.mz.mzdkplayer.ui.screen.common.VAErrorScreen
import org.mz.mzdkplayer.ui.theme.TvListItemPalette
import org.mz.mzdkplayer.viewmodel.VideoPlayerStatus

@Composable
fun BoxScope.VideoPlayerStatusLayer(
    playerStatus: VideoPlayerStatus,
    isFirstLoad: Boolean,
    suppressBuffering: Boolean = false
) {
    when {
        playerStatus is VideoPlayerStatus.Error -> {
            Box(Modifier.fillMaxSize().zIndex(2f).background(TvListItemPalette.container)) {
                VAErrorScreen(playerStatus.asDisplayString())
            }
        }
        isFirstLoad -> {
            LoadingScreen(
                stringResource(R.string.ui_label_loading_do_not_operate),
                Modifier.fillMaxSize().zIndex(1f).background(TvListItemPalette.container),
                fontSize = 18,
                arcSize = 52,
                contentColor = TvListItemPalette.content
            )
        }
        // 连续定位期间由快进/快退提示接管，避免缓冲动画频繁闪烁。
        playerStatus is VideoPlayerStatus.BUFFERING && !suppressBuffering -> {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .zIndex(1f)
                    .background(TvListItemPalette.container.copy(alpha = 0.82f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TwoArcLoading(Modifier.size(24.dp), color = TvListItemPalette.focusedSelectedContainer, strokeWidth = 4f)
                Text(
                    stringResource(R.string.ui_label_buffering_now),
                    modifier = Modifier.padding(start = 10.dp),
                    color = TvListItemPalette.content,
                    fontSize = 16.sp
                )
            }
        }
    }
}
