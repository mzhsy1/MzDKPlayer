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

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.player.core.IMzPlayer
import org.mz.mzdkplayer.tool.logic.SeekAccelerationLogic

@Composable
fun VideoPlayerSeeker(
    state: VideoPlayerState,
    isPlaying: Boolean,
    player: IMzPlayer,
    seekHold: SeekHoldState,
    focusRequester: FocusRequester = remember { FocusRequester() }
) {
    var positionMs by remember(player) { mutableLongStateOf(player.currentPosition) }
    val elapsedSeconds = remember(player) { mutableLongStateOf(player.currentPosition / 1000) }
    var durationMs by remember(player) { mutableLongStateOf(player.duration) }
    // 控制栏退场后停止读取播放器位置。重新打开时立即读取，保证首帧进度准确。
    LaunchedEffect(player) {
        withContext(Dispatchers.Main.immediate) {
            while (isActive) {
                val position = player.currentPosition
                positionMs = position
                elapsedSeconds.longValue = position / 1000
                durationMs = player.duration
                delay(200)
            }
        }
    }

    // 长按时直接显示快进/快退目标，即使播放器仍在缓冲。
    val currentPosition = { if (seekHold.visible) seekHold.targetPositionMs else positionMs }
    val duration = durationMs

    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        VideoPlayerControlsIcon(
            modifier = Modifier,
            icon = if (!isPlaying) painterResource(id = R.drawable.baseline_play_arrow_24) else painterResource(
                id = R.drawable.baseline_pause_24
            ),
            onClick = { },
            state = state,
            isPlaying = isPlaying,
            focusable = false
        )
        VideoPlayerElapsedTime(elapsedSeconds, seekHold)
        VideoPlayerControllerIndicator(
            progress = { if (duration > 0) currentPosition().toFloat() / duration else 0f },
            state = state,
            modifier = Modifier.focusRequester(focusRequester)
        )
        VideoPlayerControllerText(text = SeekAccelerationLogic.formatDuration(duration / 1000))
    }
}

@Composable
private fun VideoPlayerElapsedTime(elapsedSeconds: LongState, seekHold: SeekHoldState) {
    val seconds = if (seekHold.visible) seekHold.targetPositionMs / 1000 else elapsedSeconds.longValue
    VideoPlayerControllerText(text = SeekAccelerationLogic.formatDuration(seconds))
}
