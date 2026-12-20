/*
 * Copyright 2023 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.mz.mzdkplayer.ui.videoplayer.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import org.mz.mzdkplayer.ui.theme.TvListItemPalette

/** 只绘制播放进度，左右键和长按步进仍由播放页统一处理。 */
@Composable
fun VideoPlayerControllerIndicator(
    progress: () -> Float,
    state: VideoPlayerState,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val thickness by animateDpAsState(
        if (isFocused) 5.dp else 3.dp, tween(150), label = "Track thickness"
    )
    val thumbRadius by animateDpAsState(
        if (isFocused) 6.5.dp else 0.dp, tween(150), label = "Seek thumb"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp)
            .onFocusChanged {
                // 退出动画期间不能重新唤起遮罩。
                if (it.isFocused && state.controlsVisible) state.showControls()
            }
            .focusable(interactionSource = interactionSource)
    ) {
        val stroke = thickness.toPx()
        val radius = thumbRadius.toPx()
        val start = Offset(stroke / 2, center.y)
        val end = Offset(size.width - stroke / 2, center.y)
        val position = Offset(start.x + (end.x - start.x) * progress().coerceIn(0f, 1f), center.y)
        drawLine(TvListItemPalette.content.copy(alpha = 0.32f), start, end, stroke, StrokeCap.Round)
        if (position.x > start.x) {
            drawLine(TvListItemPalette.focusedSelectedContainer, start, position, stroke, StrokeCap.Round)
        }
        if (radius > 0f) {
            drawCircle(TvListItemPalette.focusedSelectedContainer.copy(alpha = 0.3f), radius * 1.8f, position)
            drawCircle(TvListItemPalette.focusedContainer, radius, position)
        }
    }
}
