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

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import org.mz.mzdkplayer.ui.theme.TvListItemPalette

// 沿用列表背景的色调，叠在明亮画面上时再压暗，保证文字对比度。
internal val PlaybackShade = lerp(TvListItemPalette.container, Color.Black, 0.5f)
internal val PlaybackInset = 44.dp

// 只给文字和控件所在的上下两端压暗，保留画面中央的原色。
private val ControlScrim = Brush.verticalGradient(
    0f to PlaybackShade.copy(alpha = 0.85f),
    0.18f to PlaybackShade.copy(alpha = 0.44f),
    0.36f to Color.Transparent,
    0.62f to Color.Transparent,
    0.72f to PlaybackShade.copy(alpha = 0.14f),
    0.80f to PlaybackShade.copy(alpha = 0.60f),
    1f to PlaybackShade.copy(alpha = 0.96f)
)

@Composable
fun VideoPlayerOverlay(
    state: VideoPlayerState,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    centerButton: @Composable () -> Unit,
    controls: @Composable AnimatedVisibilityScope.() -> Unit
) {
    LaunchedEffect(state.controlsVisible) {
        if (state.controlsVisible) focusRequester.requestFocus()
    }
    BackHandler(state.controlsVisible) { state.hideControls() }

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visible = state.controlsVisible,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150))
        ) {
            Box(Modifier.fillMaxSize().background(ControlScrim)) {
                controls()
            }
        }
        centerButton()
    }
}
