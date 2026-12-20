/*
 * Copyright 2024 Google LLC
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

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun AnimatedVisibilityScope.VideoPlayerMainFrame(
    mediaTitle: @Composable () -> Unit,
    playbackControls: @Composable () -> Unit
) {
    Box(Modifier.fillMaxSize().padding(horizontal = PlaybackInset).padding(top = 28.dp, bottom = 40.dp)) {
        Box(
            Modifier
                .align(Alignment.TopStart)
                .padding(end = 148.dp) // 为右上角网速或时钟留出空间
                .animateEnterExit(
                    enter = slideInVertically(tween(200)) { -it / 5 },
                    exit = slideOutVertically(tween(150)) { -it / 5 }
                )
        ) { mediaTitle() }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .animateEnterExit(
                    enter = slideInVertically(tween(200)) { it / 6 },
                    exit = slideOutVertically(tween(150)) { it / 6 }
                )
        ) { playbackControls() }
    }
}
