package org.mz.mzdkplayer.ui.screen.common

import androidx.compose.foundation.Image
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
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
import org.mz.mzdkplayer.tool.server.RemoteProtocol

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
internal fun RemoteInputQRPanel(
    protocol: RemoteProtocol,
    accent: Color,
    error: String?,
    modifier: Modifier = Modifier,
    onReceiveConfig: (RemoteConfig) -> Unit
) {
    val context = LocalContext.current
    val currentOnReceive by rememberUpdatedState(onReceiveConfig)
    val panel = produceState(RemoteInputState(), context, protocol) {
        value = RemoteInputState()
        withContext(Dispatchers.IO) {
            val localIp = Tools.getLocalIpAddress()
            if (localIp == null) {
                value = RemoteInputState(error = R.string.ui_label_no_wifi_or_cannot_get_ip)
                return@withContext
            }

            val result = Tools.startServerOnAvailablePort(9382, protocol = protocol) { config ->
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

    val muted = Color(0xFFB9BAC8)
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (panel.qrCode != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.connection_scan), null, Modifier.size(24.dp), accent)
                Text(
                    text = stringResource(R.string.connection_scan_title),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            Text(
                text = stringResource(R.string.ui_label_mobile_and_tv_same_lan),
                color = muted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
            // ZXing 已生成四周白边，随可用高度等比缩放，避免截到定位角。
            Box(Modifier.weight(1f).padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                Image(
                    bitmap = panel.qrCode,
                    contentDescription = stringResource(R.string.ui_label_quick_input_via_mobile_qr_scan),
                    modifier = Modifier.sizeIn(maxWidth = 228.dp, maxHeight = 228.dp).aspectRatio(1f).clip(RoundedCornerShape(16.dp)),
                )
            }
        }
        // 即使二维码生成失败，仍可在手机浏览器中直接打开服务地址。
        if (panel.url != null) {
            Text(
                text = stringResource(R.string.connection_browser),
                color = muted,
                fontSize = 13.sp,
            )
            Text(
                text = panel.url,
                color = accent,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 4.dp),
            )
        } else {
            Text(
                text = stringResource(panel.error ?: R.string.ui_label_initializing_service),
                color = if (panel.error != null) Color(0xFFFF9A92) else muted,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (!error.isNullOrBlank()) {
            Text(
                text = error,
                color = Color(0xFFFF9A92),
                fontSize = 13.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}
