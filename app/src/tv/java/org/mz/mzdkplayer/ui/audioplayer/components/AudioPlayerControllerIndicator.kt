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

package org.mz.mzdkplayer.ui.audioplayer.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.mz.mzdkplayer.common.handleDPadKeyEvents

@Composable
internal fun AudioPlayerControllerIndicator(
    progress: () -> Float,
    onStep: (Int) -> Unit,
    onTogglePlayback: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val emphasis by animateFloatAsState(if (focused) 1f else 0f, label = "Seek focus")
    Canvas(
        modifier = modifier
            .height(22.dp)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress(), 0f..1f) }
            .onFocusChanged { focused = it.isFocused }
            .handleDPadKeyEvents(
                onLeft = { onStep(-1) },
                onRight = { onStep(1) },
                onEnter = onTogglePlayback
            )
            .focusable()
    ) {
        val inset = 7.dp.toPx()
        val start = Offset(inset, center.y)
        val end = Offset(size.width - inset, center.y)
        val thumb = Offset(inset + (end.x - inset) * progress(), center.y)
        val stroke = (3f + emphasis * 2f).dp.toPx()
        drawLine(VinylWhite.copy(alpha = 0.23f + emphasis * 0.24f), start, end, stroke, StrokeCap.Round)
        drawLine(VinylAccent, start, thumb, stroke, StrokeCap.Round)
        drawCircle(VinylAccent, (3.5f + emphasis * 3f).dp.toPx(), thumb)
        if (focused) drawCircle(VinylWhite, 3.dp.toPx(), thumb)
    }
}
