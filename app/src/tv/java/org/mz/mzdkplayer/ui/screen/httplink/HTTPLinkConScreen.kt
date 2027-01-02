package org.mz.mzdkplayer.ui.screen.httplink

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import java.util.UUID
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.model.HTTPLinkConnection
import org.mz.mzdkplayer.tool.Tools
import org.mz.mzdkplayer.tool.server.RemoteProtocol
import org.mz.mzdkplayer.ui.screen.common.ConnectionFields
import org.mz.mzdkplayer.ui.screen.common.ConnectionFileRow
import org.mz.mzdkplayer.ui.screen.common.ConnectionForm
import org.mz.mzdkplayer.ui.screen.common.MzToast
import org.mz.mzdkplayer.ui.screen.common.rememberMzToastState
import org.mz.mzdkplayer.viewmodel.HTTPLinkConViewModel
import org.mz.mzdkplayer.viewmodel.HTTPLinkListViewModel

/**
 * HTTP Link 连接与文件浏览界面
 */
@Composable
fun HTTPLinkConScreen(
    mainNavController: NavHostController,
    connectionId: String? = null,
    httpLinkListViewModel: HTTPLinkListViewModel
) {
    // 使用 HTTPLink 的 ViewModel
    val httpLinkConViewModel: HTTPLinkConViewModel = viewModel()

    // UI 状态由 ViewModel 管理
    val connectionStatus by httpLinkConViewModel.connectionStatus.collectAsState()
    val fileList by httpLinkConViewModel.fileList.collectAsState()

    val toastState = rememberMzToastState()
    val coroutineScope = rememberCoroutineScope()

    // 编辑模式：连接列表带 connId 进入时，用已有连接回填表单
    val editingConnection = remember(connectionId) {
        connectionId?.let { httpLinkListViewModel.getConnectionById(it) }
    }

    // 用户输入状态 - HTTPLink 需要服务器地址和共享名称
    val serverAddressField = remember(connectionId) { TextFieldState(editingConnection?.serverAddress ?: "") } // HTTP 服务器地址 (例如 http://192.168.1.4:81)
    val shareNameField = remember(connectionId) { TextFieldState(editingConnection?.shareName ?: "") } // HTTPLink 共享路径 (例如 /movies)
    val aliasNameField = remember(connectionId) { TextFieldState(editingConnection?.name ?: "") } // 连接别名

    // 用于控制键盘
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val serverAddress = serverAddressField.text.toString()
    val shareName = shareNameField.text.toString()
    var currentPath by remember { mutableStateOf("") }

    ConnectionForm(
        protocol = RemoteProtocol.HTTP,
        editing = editingConnection != null,
        status = connectionStatus,
        fields = ConnectionFields(
            server = serverAddressField,
            alias = aliasNameField,
            share = shareNameField,
        ),
        onTest = test@ {
            val aliasName = aliasNameField.text.toString()
            keyboardController?.hide() // 隐藏键盘
            currentPath = ""
            if (!Tools.validateConnectionParams(serverAddress, shareName = shareName, aliasName = aliasName)) {
                return@test
            }
            // 构建完整的 URL，确保以 / 结尾
            val fullUrl = if (shareName.startsWith("/")) {
                "$serverAddress$shareName"
            } else {
                "$serverAddress/$shareName"
            }
            // 确保最终 URL 以 / 结尾，以便访问目录
            val normalizedUrl = if (!fullUrl.endsWith("/")) {
                "$fullUrl/"
            } else {
                fullUrl
            }
            // 创建临时连接对象用于连接
            httpLinkConViewModel.connectToHTTPLink(normalizedUrl) // 传递确保以 / 结尾的完整 URL
        },
        onSave = save@ {
            val aliasName = aliasNameField.text.toString()
            keyboardController?.hide()
            currentPath = ""
            if (!Tools.validateConnectionParams(serverAddress, shareName = shareName, aliasName = aliasName)) {
                return@save
            }
            // 创建 HTTPLinkConnection 数据对象
            val newConnection = HTTPLinkConnection(
                id = editingConnection?.id ?: UUID.randomUUID().toString(),
                name = aliasName.ifBlank { context.getString(R.string.ui_label_unnamed_http_connection) },
                serverAddress = serverAddress.trimEnd('/'),
                shareName = if (!shareName.endsWith("/")) shareName.plus("/") else shareName
            )
            val editing = editingConnection
            if (editing != null) {
                // 编辑模式：只改了别名这类非连接信息时，不必重新测试连接
                val networkChanged = serverAddress.trimEnd('/') != editing.serverAddress ||
                        shareName != editing.shareName
                if (networkChanged && !httpLinkConViewModel.isConnected()) {
                    toastState.show(context.getString(R.string.ui_label_save_after_successful_connection), coroutineScope)
                    return@save
                }
                httpLinkListViewModel.updateConnection(newConnection)
                toastState.show(context.getString(R.string.ui_label_http_link_connection_saved), coroutineScope)
                mainNavController.popBackStack()
            } else if (httpLinkConViewModel.isConnected()) {
                if (httpLinkListViewModel.addConnection(newConnection)) {
                    toastState.show(context.getString(R.string.ui_label_http_link_connection_saved), coroutineScope)
                } else {
                    toastState.show(
                        context.getString(R.string.ui_label_save_failed_connection_exists),
                        coroutineScope
                    )
                }
            } else {
                toastState.show(context.getString(R.string.ui_label_save_after_successful_connection), coroutineScope)
            }
        },
        onDisconnect = {
            keyboardController?.hide()
            currentPath = ""
            httpLinkConViewModel.disconnectHTTPLink()
        },
        files = fileList,
        currentPath = "${serverAddress.trimEnd('/')}/${shareName.trim('/')}/$currentPath",
    ) { item ->
        ConnectionFileRow(item.name, item.isDirectory, enabled = httpLinkConViewModel.isConnected()) {
            if (item.isDirectory) {
                currentPath += item.path
                httpLinkConViewModel.listFiles("${serverAddress.trimEnd('/')}/${shareName.trim('/')}/$currentPath")
            } else {
                toastState.show(context.getString(R.string.ui_label_http_file_clicked, item.name), coroutineScope)
            }
        }
    }
    MzToast(state = toastState)
}
