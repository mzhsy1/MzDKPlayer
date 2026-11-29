package org.mz.mzdkplayer.ui.screen.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.ui.theme.MyFileListItemColor

@Composable
fun ISODialog(
    onDismiss: () -> Unit,
    fileName: String? = "未知 ISO 文件",
    titles: List<String>,
    currentUri: String,
    onTitleSelected: (String) -> Unit,
    onCloseClick: () -> Unit
) {
    TvDialog(onDismissRequest = onDismiss, modifier = Modifier.width(420.dp).height(460.dp)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (fileName != null) {
                Text(
                    text = "ISO 文件：$fileName",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "ISO 内视频标题列表（共 ${titles.size} 个）",
                style = MaterialTheme.typography.titleMedium
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(titles) { title ->
                    ListItem(
                        headlineContent = { Text(text = title) },
                        colors = MyFileListItemColor(),
                        onClick = { onTitleSelected(title) },
                        selected = false
                    )
                }
            }
            MyIconButton(
                text = stringResource(R.string.ui_label_close_popup),
                icon = R.drawable.close24dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = onCloseClick
            )
        }
    }
}
