package org.mz.mzdkplayer.ui.videoplayer.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.Text
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.player.core.MzIsoTitle
import org.mz.mzdkplayer.ui.theme.TvListItemPalette
import org.mz.mzdkplayer.ui.theme.mySideListItemColor

@Composable
fun IsoTitlePanel(
    lists: List<MzIsoTitle>,
    onTitleSelected: (MzIsoTitle) -> Unit
) {
    val focus = rememberPanelListFocus(lists.size, lists.indexOfFirst { it.isSelected })

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "ISO " + stringResource(R.string.ui_label_video_track),
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            color = TvListItemPalette.content,
            fontSize = 24.sp,
            modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 10.dp)
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = focus.listState
        ) {
            items(lists.size) { index ->
                val title = lists[index]

                ListItem(
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .then(focus.item(index)),
                    selected = title.isSelected,
                    shape = ListItemDefaults.shape(RoundedCornerShape(12.dp)),
                    colors = mySideListItemColor(),
                    headlineContent = {
                        Text(text = title.name)
                    },
                    // 🌟 在标题下方显示时长
                    supportingContent = {
                        Text(
                            text = title.durationText,
                            fontSize = 12.sp
                        )
                    },
                    leadingContent = if (title.isSelected) {
                        { Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.ui_label_selected)) }
                    } else null,
                    onClick = {
                        onTitleSelected(title)
                    }
                )
            }
        }
    }
}
