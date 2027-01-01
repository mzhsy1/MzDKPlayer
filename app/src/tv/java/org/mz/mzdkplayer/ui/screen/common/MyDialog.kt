package org.mz.mzdkplayer.ui.screen.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.common.MzToastManager

@Composable
fun MyFileDialog(
    onDismiss: () -> Unit,
    fileName: String? = "未知文件名",
    onEditClick: () -> Unit,
    onCloseClick: () -> Unit
) {
    val deleteHint = stringResource(R.string.ui_label_click_to_delete)
    TvDialog(onDismissRequest = onDismiss, modifier = Modifier.width(300.dp)) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (fileName != null) {
                Text(
                    text = fileName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            MyIconButton(
                text = stringResource(R.string.ui_label_modify_file_media_info),
                icon = R.drawable.save24dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = onEditClick
            )
            MyIconButton(
                text = stringResource(R.string.ui_label_delete_file_media_info),
                icon = R.drawable.delete24dp,
                    destructive = true,
                modifier = Modifier.fillMaxWidth(),
                onClick = { MzToastManager.show(deleteHint) }
            )
            MyIconButton(
                text = stringResource(R.string.ui_label_close_popup),
                icon = R.drawable.close24dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = onCloseClick
            )
        }
    }
}
