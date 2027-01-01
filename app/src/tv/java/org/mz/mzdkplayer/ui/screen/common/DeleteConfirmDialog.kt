package org.mz.mzdkplayer.ui.screen.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import org.mz.mzdkplayer.R

@Composable
fun DeleteConfirmDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmLabel: String = stringResource(R.string.ui_label_delete)
) {
    val cancelFocusRequester = remember { FocusRequester() }
    TvDialog(onDismissRequest = onDismiss, modifier = Modifier.width(420.dp)) {
        LaunchedEffect(Unit) { cancelFocusRequester.requestFocus() }
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleLarge)
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = LocalContentColor.current.copy(alpha = 0.85f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
            ) {
                MyIconButton(
                    text = stringResource(R.string.ui_label_cancel),
                    icon = R.drawable.close24dp,
                    modifier = Modifier.focusRequester(cancelFocusRequester),
                    onClick = onDismiss
                )
                MyIconButton(
                    text = confirmLabel,
                    icon = R.drawable.delete24dp,
                    destructive = true,
                    onClick = onConfirm
                )
            }
        }
    }
}
