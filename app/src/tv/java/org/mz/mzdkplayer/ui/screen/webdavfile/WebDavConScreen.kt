package org.mz.mzdkplayer.ui.screen.webdavfile

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import java.util.UUID
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.common.MzToastManager
import org.mz.mzdkplayer.data.model.WebDavConnection
import org.mz.mzdkplayer.tool.Tools
import org.mz.mzdkplayer.tool.server.RemoteProtocol
import org.mz.mzdkplayer.ui.screen.common.ConnectionFields
import org.mz.mzdkplayer.ui.screen.common.ConnectionFileRow
import org.mz.mzdkplayer.ui.screen.common.ConnectionForm
import org.mz.mzdkplayer.viewmodel.WebDavConViewModel
import org.mz.mzdkplayer.viewmodel.WebDavListViewModel

/**
 * WebDAV 连接界面
 */
@Composable
fun WebDavConScreen(
    mainNavController: NavHostController,
    connectionId: String? = null,
    webDavListViewModel: WebDavListViewModel
) {
    val webDavConViewModel: WebDavConViewModel = viewModel()

    // UI 状态由 ViewModel 管理
    val connectionStatus by webDavConViewModel.connectionStatus.collectAsState()
    val fileList by webDavConViewModel.fileList.collectAsState()
    var currentPath by remember { mutableStateOf("") }

    // 编辑模式：连接列表带 connId 进入时，用已有连接回填表单
    val editingConnection = remember(connectionId) {
        connectionId?.let { webDavListViewModel.getConnectionById(it) }
    }

    // 用户输入状态 - baseUrl 现在表示完整的路径
    val baseUrlField = remember(connectionId) { TextFieldState(editingConnection?.baseUrl ?: "") }
    val usernameField = remember(connectionId) { TextFieldState(editingConnection?.username ?: "") }
    val passwordField = remember(connectionId) { TextFieldState(editingConnection?.password ?: "") }
    val aliasNameField = remember(connectionId) { TextFieldState(editingConnection?.name ?: "") }

    // 用于控制键盘
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current

    ConnectionForm(
        protocol = RemoteProtocol.WebDAV,
        editing = editingConnection != null,
        status = connectionStatus,
        fields = ConnectionFields(
            server = baseUrlField,
            alias = aliasNameField,
            username = usernameField,
            password = passwordField,
        ),
        onTest = test@ {
            val baseUrl = baseUrlField.text.toString()
            val username = usernameField.text.toString()
            val password = passwordField.text.toString()
            keyboardController?.hide()
            currentPath = "" // 使用完整的 baseUrl 作为当前路径
            if (!Tools.validateWebConnectionParams(serverAddress = baseUrl)) {
                return@test
            }
            webDavConViewModel.connectToWebDav(baseUrl, username, password, true)
        },
        onSave = save@ {
            val baseUrl = baseUrlField.text.toString()
            val username = usernameField.text.toString()
            val password = passwordField.text.toString()
            val aliasName = aliasNameField.text.toString()
            keyboardController?.hide()
            currentPath = baseUrl
            if (!Tools.validateWebConnectionParams(serverAddress = baseUrl)) {
                return@save
            }

            val newConnection = WebDavConnection(
                id = editingConnection?.id ?: UUID.randomUUID().toString(),
                name = aliasName.ifBlank { context.getString(R.string.ui_label_unnamed_webdav_connection) },
                baseUrl = baseUrl, // 保存完整路径
                username = username,
                password = password
            )

            val editing = editingConnection
            if (editing != null) {
                // 编辑模式：只改了别名这类非连接信息时，不必重新测试连接
                val networkChanged = baseUrl != editing.baseUrl ||
                        username != editing.username ||
                        password != editing.password
                if (networkChanged && !webDavConViewModel.isConnected()) {
                    MzToastManager.show(context.getString(R.string.ui_label_save_after_successful_connection))
                    return@save
                }
                webDavListViewModel.updateConnection(newConnection)
                MzToastManager.show(context.getString(R.string.ui_label_connection_saved))
                mainNavController.popBackStack()
            } else if (webDavConViewModel.isConnected()) {
                if (webDavListViewModel.addConnection(newConnection)) {
                    MzToastManager.show(context.getString(R.string.ui_label_connection_saved))
                } else {
                    MzToastManager.show(
                        context.getString(R.string.ui_label_save_failed_connection_exists)
                    )
                }
            } else {
                MzToastManager.show(context.getString(R.string.ui_label_save_after_successful_connection))
            }
        },
        onDisconnect = {
            keyboardController?.hide()
            currentPath = ""
            webDavConViewModel.disconnectWebDav()
        },
        files = fileList,
        currentPath = currentPath.ifBlank { baseUrlField.text.toString() },
    ) { item ->
        ConnectionFileRow(item.name, item.isDirectory, item.size, enabled = webDavConViewModel.isConnected()) {
            if (item.isDirectory) {
                currentPath = item.path
                webDavConViewModel.listFiles(
                    "${baseUrlField.text.toString().trimEnd('/')}/${currentPath.trim('/')}",
                    usernameField.text.toString(),
                    passwordField.text.toString(),
                )
            } else {
                MzToastManager.show(context.getString(R.string.ui_label_http_file_clicked, item.name))
            }
        }
    }
}
