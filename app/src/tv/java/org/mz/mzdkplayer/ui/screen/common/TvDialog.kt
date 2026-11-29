package org.mz.mzdkplayer.ui.screen.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import org.mz.mzdkplayer.ui.theme.tvDialogColors

@Composable
internal fun TvDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    properties: DialogProperties = DialogProperties(),
    content: @Composable BoxScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        var activationPress by remember { mutableStateOf<Pair<Key, Long>?>(null) }
        Surface(
            modifier = modifier.onPreviewKeyEvent { event ->
                when (event.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        val nativeEvent = event.nativeKeyEvent
                        val press = event.key to nativeEvent.downTime
                        when (event.type) {
                            KeyEventType.KeyDown -> {
                                if (nativeEvent.repeatCount == 0) activationPress = press
                                // 保留在弹窗内开始的长按，拦截打开弹窗前开始的按键。
                                activationPress != press
                            }
                            KeyEventType.KeyUp -> {
                                val startedInDialog = activationPress == press
                                if (startedInDialog) activationPress = null
                                !startedInDialog || nativeEvent.isCanceled
                            }
                            else -> false
                        }
                    }
                    else -> false
                }
            },
            shape = MaterialTheme.shapes.large,
            colors = tvDialogColors(),
            border = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))),
            content = content
        )
    }
}
