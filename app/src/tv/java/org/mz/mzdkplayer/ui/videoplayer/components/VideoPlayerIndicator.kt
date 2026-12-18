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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

/**
 * 控制栏里的进度条。**只负责显示**，左右键不在这里处理。
 *
 * 长按快进/快退统一由播放页（`VideoPlayerScreen` 的 D-Pad 处理）驱动：这里跟着 `progress` 画即可。
 * 之前这里各写了一套「长按加速」并依赖焦点态（`isSelected` 恒为 false 导致本地累加的进度画不出来），
 * 结果是控制栏可见时长按既看不到定位、步长也不放大 —— 现在只有一条路径，行为一致。
 */
@Composable
fun RowScope.VideoPlayerControllerIndicator(
    progress: () -> Float,
    state: VideoPlayerState,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val color = Color.White
    val strokeWidth by animateDpAsState(
        targetValue = if (isFocused) 12.5.dp else 5.dp,
        label = "Playback progress thickness"
    )

    Canvas(
        modifier = modifier
            .weight(1f)
            .height(12.5.dp)
            .padding(horizontal = 4.dp)
            .onFocusChanged {
                // 控制栏退出动画期间，进度条失焦不能重新唤起遮罩。
                if (it.isFocused && state.controlsVisible) state.showControls()
            }
            .focusable(interactionSource = interactionSource),
        onDraw = {
            val yOffset = size.height / 2
            val currentProgressX = size.width * progress().coerceIn(0f, 1f)
            val thickness = strokeWidth.toPx()
            drawLine(
                color = color.copy(alpha = 0.24f),
                start = Offset(x = 0f, y = yOffset),
                end = Offset(x = size.width, y = yOffset),
                strokeWidth = thickness,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(x = 0f, y = yOffset),
                end = Offset(x = currentProgressX, y = yOffset),
                strokeWidth = thickness,
                cap = StrokeCap.Round
            )
            // 进度条末尾的小圆球
            drawCircle(
                color = color,
                radius = thickness * 0.8f,
                center = Offset(x = currentProgressX, y = yOffset)
            )
        }
    )
}
