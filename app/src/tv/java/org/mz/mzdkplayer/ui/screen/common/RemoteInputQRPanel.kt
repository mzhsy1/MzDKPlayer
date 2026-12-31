package org.mz.mzdkplayer.ui.screen.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.common.MzToastManager
import org.mz.mzdkplayer.tool.Tools
import org.mz.mzdkplayer.tool.server.RemoteConfig

private data class RemoteInputState(
    val url: String? = null,
    val qrCode: ImageBitmap? = null,
    val error: Int? = null,
)

// 手机端留空的字段不覆盖当前输入。SMB 端口可以主动清空，单独处理。
internal fun TextFieldState.fillFromRemote(text: String?) {
    if (!text.isNullOrBlank()) setTextAndPlaceCursorAtEnd(text)
}

/**
 * 通用组件：显示二维码并启动本地 HTTP 服务器接收手机输入
 * @param modifier 布局修饰符
 * @param onReceiveConfig 当收到手机端发来的配置时的回调
 */
@Composable
fun RemoteInputQRPanel(
    modifier: Modifier = Modifier,
    includePort: Boolean = false,
    onReceiveConfig: (RemoteConfig) -> Unit
) {
    val context = LocalContext.current
    val currentOnReceive by rememberUpdatedState(onReceiveConfig)
    val panel = produceState(RemoteInputState(), context, includePort) {
        value = RemoteInputState()
        withContext(Dispatchers.IO) {
            val localIp = Tools.getLocalIpAddress()
            if (localIp == null) {
                value = RemoteInputState(error = R.string.ui_label_no_wifi_or_cannot_get_ip)
                return@withContext
            }

            val result = Tools.startServerOnAvailablePort(9382, includePort = includePort) { config ->
                if (isActive) {
                    currentOnReceive(config)
                    MzToastManager.show(context.getString(R.string.ui_label_mobile_config_received))
                }
            }
            if (result == null) {
                value = RemoteInputState(error = R.string.ui_label_port_occupied_cannot_start_service)
                return@withContext
            }

            val (server, port) = result
            // 在同一协程里持有服务器，生成二维码时退出页面也能释放端口。
            try {
                val url = "http://$localIp:$port"
                val qrCode = withContext(Dispatchers.Default) { Tools.generateQRCode(url) }
                value = RemoteInputState(url, qrCode)
                awaitCancellation()
            } finally {
                server.stop()
            }
        }
    }.value

    // UI 布局
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (panel.qrCode != null) {
            Text(
                text = stringResource(R.string.ui_label_quick_input_via_mobile_qr_scan),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            // 二维码容器 (白色背景，圆角)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .padding(12.dp)
            ) {
                Image(
                    bitmap = panel.qrCode,
                    contentDescription = stringResource(R.string.ui_label_quick_input_via_mobile_qr_scan),
                    modifier = Modifier.size(240.dp)
                )
            }
        }

        // 即使二维码生成失败，仍可在手机浏览器中直接打开服务地址。
        if (panel.url != null) {
            Text(
                text = stringResource(R.string.ui_label_or_access_via_browser, panel.url),
                color = Color.LightGray,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 16.dp)
            )

            Text(
                text = stringResource(R.string.ui_label_mobile_and_tv_same_lan),
                color = Color.Gray,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(top = 4.dp)
            )

        } else {
            // 错误或加载状态
            Text(
                text = stringResource(panel.error ?: R.string.ui_label_initializing_service),
                color = if (panel.error != null) Color.Red else Color.Gray,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
