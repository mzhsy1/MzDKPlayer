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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.player.core.IMzPlayer
import org.mz.mzdkplayer.ui.theme.TvListItemPalette

@Composable
fun VideoPlayerSeeker(
    state: VideoPlayerState,
    player: IMzPlayer,
    seekHold: SeekHoldState,
    focusRequester: FocusRequester,
    playbackSpeed: Float,
    transportControls: @Composable () -> Unit
) {
    var positionMs by remember(player) { mutableLongStateOf(player.currentPosition) }
    val elapsedSeconds = remember(player) { mutableLongStateOf(player.currentPosition / 1000) }
    var durationMs by remember(player) { mutableLongStateOf(player.duration) }
    // 只在控制栏显示时轮询。毫秒进度只在绘制时读，文字单独按秒刷新。
    LaunchedEffect(player) {
        while (isActive) {
            val position = player.currentPosition
            positionMs = position
            elapsedSeconds.longValue = position / 1000
            durationMs = player.duration
            delay(200)
        }
    }

    val duration = durationMs
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        VideoPlayerControllerIndicator(
            progress = {
                val current = if (seekHold.visible) seekHold.targetPositionMs else positionMs
                if (duration > 0) current.toFloat() / duration else 0f
            },
            state = state,
            modifier = Modifier.focusRequester(focusRequester)
        )
        // 三处独立对齐，时长跨小时、切换语言或切换倍速都不会挪动中间的播放键。
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.align(Alignment.CenterStart)) {
                ElapsedTime(elapsedSeconds, duration, seekHold)
            }
            transportControls()
            PlaybackDetails(playbackSpeed, Modifier.align(Alignment.CenterEnd))
        }
    }
}

@Composable
private fun ElapsedTime(elapsedSeconds: LongState, duration: Long, seekHold: SeekHoldState) {
    val seconds = if (seekHold.visible) seekHold.targetPositionMs / 1000 else elapsedSeconds.longValue
    VideoPlayerTime(seconds, duration / 1000)
}

@Composable
private fun PlaybackDetails(speed: Float, modifier: Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.player_speed),
            contentDescription = stringResource(R.string.ui_label_speed),
            tint = TvListItemPalette.content,
            modifier = Modifier.size(20.dp)
        )
        Text("$speed×", color = TvListItemPalette.content, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Spacer(
            Modifier.padding(horizontal = 9.dp)
                .width(1.dp).height(16.dp).background(TvListItemPalette.content.copy(alpha = 0.32f))
        )
        // 遥控器菜单键提示，不参与方向键焦点导航。
        Text(
            text = "MENU",
            color = TvListItemPalette.content,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .border(1.dp, TvListItemPalette.content.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                .padding(horizontal = 5.dp, vertical = 2.dp)
        )
        Text(stringResource(R.string.ui_label_settings), color = TvListItemPalette.content, fontSize = 15.sp)
    }
}
