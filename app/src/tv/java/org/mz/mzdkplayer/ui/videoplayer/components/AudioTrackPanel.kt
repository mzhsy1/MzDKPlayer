package org.mz.mzdkplayer.ui.videoplayer.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.Text
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.common.focusOnInitialVisibility
import org.mz.mzdkplayer.player.core.MzBasicTrack
import org.mz.mzdkplayer.ui.common.audioFormatIconType
import org.mz.mzdkplayer.ui.common.audioTrackLabels
import org.mz.mzdkplayer.ui.theme.TvListItemPalette
import org.mz.mzdkplayer.ui.theme.mySideListItemColor

@Composable
fun AudioTrackPanel(
    lists: List<MzBasicTrack>, // 替换为统一接口数据
    onTrackSelected: (MzBasicTrack) -> Unit // 选中回调，丢给播放器处理
) {
    val focusRequester = remember { FocusRequester() }
    val isVis = remember { mutableStateOf(false) }
    val labels = audioTrackLabels(lists)
    val listState = rememberLazyListState()

    // 未报告选中轨道时只把焦点放到第一项，不把它标为当前音轨。
    val focusIndex = lists.indexOfFirst { it.isSelected }.coerceAtLeast(0)
    LaunchedEffect(focusIndex, lists.size) {
        if (lists.isNotEmpty()) listState.scrollToItem(focusIndex)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.ui_label_audio_track),
            fontWeight = FontWeight.Bold,
            color = TvListItemPalette.content,
            fontSize = 24.sp,
            modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 10.dp)
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focusRequester),
            state = listState
        ) {
            if (lists.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(300.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.ui_label_no_audio_tracks_in_file),
                            fontWeight = FontWeight.Bold,
                            color = TvListItemPalette.content,
                            fontSize = 20.sp
                        )
                    }
                }
            } else {
                items(lists.size) { index ->
                    val track = lists[index]
                    val label = labels[index]
                    ListItem(
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .let {
                                if (index == focusIndex) it.focusOnInitialVisibility(isVis) else it
                            },
                        selected = track.isSelected,
                        shape = ListItemDefaults.shape(RoundedCornerShape(12.dp)),
                        colors = mySideListItemColor(),
                        headlineContent = { Text(label.headline) },
                        overlineContent = if (label.details.isEmpty()) null else {
                            { Text(label.details, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        },
                        leadingContent = if (track.isSelected) {
                            { Icon(Icons.Rounded.Check, contentDescription = null) }
                        } else null,
                        trailingContent = if (track.mimeType.isBlank()) null else {
                            { Icon(painterResource(audioFormatIconType(track.mimeType)), contentDescription = null) }
                        },
                        onClick = { onTrackSelected(track) },
                    )
                }
            }
        }
    }
}
