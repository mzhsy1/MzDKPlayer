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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.player.core.MzVideoTrack
import org.mz.mzdkplayer.ui.theme.TvListItemPalette

@Composable
fun VideoPlayerMediaTitle(
    title: String,
    statusText: String,
    isPlaying: Boolean,
    fileDate: String,
    track: MzVideoTrack?
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            text = title,
            fontSize = 27.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.SemiBold,
            color = TvListItemPalette.content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val dotColor = if (isPlaying) TvListItemPalette.focusedSelectedContainer else TvListItemPalette.selectedContainer
                Spacer(Modifier.size(7.dp).background(dotColor, CircleShape))
                Text(
                    text = statusText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = TvListItemPalette.content,
                    maxLines = 1
                )
            }
            if (fileDate.isNotBlank()) {
                Spacer(Modifier.width(1.dp).height(12.dp).background(TvListItemPalette.content.copy(alpha = 0.4f)))
                Text(text = fileDate, color = TvListItemPalette.content.copy(alpha = 0.84f), fontSize = 14.sp, maxLines = 1)
            }
            if (track != null) {
                if (track.height > 0) FormatBadge("${track.height}p")
                when {
                    track.isDolbyVision -> FormatBadge(stringResource(R.string.ui_label_dolby_vision))
                    track.isHdr10 -> FormatBadge("HDR")
                }
            }
        }
    }
}

@Composable
private fun FormatBadge(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .border(1.dp, TvListItemPalette.content.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
        fontSize = 12.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = TvListItemPalette.content,
        maxLines = 1
    )
}
