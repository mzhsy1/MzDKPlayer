package org.mz.mzdkplayer.ui.audioplayer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.DenseListItem
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.Text
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.model.AudioItem
import org.mz.mzdkplayer.ui.videoplayer.components.rememberPanelListFocus

private val QueueBackground = Color(0xFF19181A)

@Composable
internal fun AudioListPanel(
    selectedIndex: Int,
    tracks: List<AudioItem>,
    onSelect: (Int) -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(QueueBackground)
            .padding(start = 22.dp, end = 38.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 28.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                painterResource(R.drawable.queuemusic),
                contentDescription = null,
                tint = VinylAccent,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = stringResource(R.string.ui_label_playlist),
                modifier = Modifier.weight(1f),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
            if (selectedIndex in tracks.indices) {
                Text(
                    text = stringResource(R.string.phone_image_counter, selectedIndex + 1, tracks.size),
                    color = VinylAccent,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.12f)))
        if (tracks.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.ui_label_playlist_empty),
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 16.sp
                )
            }
            return@Column
        }

        // 只在打开列表时定位到当前曲目，自动切歌时保留用户正在浏览的位置。
        val focus = rememberPanelListFocus(tracks.size, selectedIndex)
        val colors = ListItemDefaults.colors(
            contentColor = Color.White.copy(alpha = 0.88f),
            selectedContainerColor = VinylAccent.copy(alpha = 0.12f),
            selectedContentColor = VinylAccent,
            focusedContainerColor = Color.White,
            focusedContentColor = QueueBackground,
            pressedContainerColor = VinylAccent,
            pressedContentColor = QueueBackground
        )
        LazyColumn(
            state = focus.listState,
            contentPadding = PaddingValues(top = 14.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(tracks.size) { index ->
                val current = index == selectedIndex
                DenseListItem(
                    selected = current,
                    onClick = { onSelect(index) },
                    modifier = Modifier.fillMaxWidth().then(focus.item(index)),
                    shape = ListItemDefaults.shape(RoundedCornerShape(10.dp)),
                    scale = ListItemDefaults.scale(focusedScale = 1.02f),
                    colors = colors,
                    leadingContent = {
                        Text(text = (index + 1).toString().padStart(2, '0'), fontSize = 12.sp)
                    },
                    headlineContent = {
                        Text(
                            text = tracks[index].fileName,
                            fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    trailingContent = if (current) {
                        {
                            Icon(
                                painterResource(R.drawable.baseline_music_note_24),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else null
                )
            }
        }
    }
}
