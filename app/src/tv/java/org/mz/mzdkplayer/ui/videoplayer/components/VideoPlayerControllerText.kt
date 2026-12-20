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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import org.mz.mzdkplayer.tool.logic.SeekAccelerationLogic
import org.mz.mzdkplayer.ui.theme.TvListItemPalette

private val TimeStyle = TextStyle(
    fontSize = 16.sp,
    fontWeight = FontWeight.Medium,
    fontFeatureSettings = "tnum"
)

@Composable
internal fun VideoPlayerTime(elapsedSeconds: Long, durationSeconds: Long) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = SeekAccelerationLogic.formatDuration(elapsedSeconds),
            modifier = Modifier.alignByBaseline(),
            style = TimeStyle,
            fontSize = 19.sp,
            color = TvListItemPalette.content
        )
        Text(
            text = "/",
            modifier = Modifier.alignByBaseline(),
            style = TimeStyle,
            color = TvListItemPalette.content.copy(alpha = 0.45f)
        )
        Text(
            text = if (durationSeconds > 0) SeekAccelerationLogic.formatDuration(durationSeconds) else "--:--",
            modifier = Modifier.alignByBaseline(),
            style = TimeStyle,
            color = TvListItemPalette.content.copy(alpha = 0.8f)
        )
    }
}
