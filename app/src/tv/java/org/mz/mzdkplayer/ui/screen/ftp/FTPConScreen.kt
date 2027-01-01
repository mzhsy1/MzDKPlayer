package org.mz.mzdkplayer.ui.screen.ftp

import android.annotation.SuppressLint
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import java.util.UUID
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.model.FTPConnection
import org.mz.mzdkplayer.tool.Tools
import org.mz.mzdkplayer.tool.server.RemoteProtocol
import org.mz.mzdkplayer.ui.screen.common.ConnectionFields
import org.mz.mzdkplayer.ui.screen.common.ConnectionFileRow
import org.mz.mzdkplayer.ui.screen.common.ConnectionForm
import org.mz.mzdkplayer.ui.screen.common.MzToast
import org.mz.mzdkplayer.ui.screen.common.rememberMzToastState
import org.mz.mzdkplayer.viewmodel.FTPConViewModel
import org.mz.mzdkplayer.viewmodel.FTPListViewModel

/**
 * FTP 连接界面
 */
@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun FTPConScreen(
    mainNavController: NavHostController,
    connectionId: String? = null,
    ftpListViewModel: FTPListViewModel
) {
    // 使用 FTP 的 ViewModel
    val ftpConViewModel: FTPConViewModel = viewModel()

    // UI 状态由 ViewModel 管理
    val connectionStatus by ftpConViewModel.connectionStatus.collectAsState()
    val fileList by ftpConViewModel.fileList.collectAsState()
    val currentPath by ftpConViewModel.currentPath.collectAsState()

    val toastState = rememberMzToastState()
    val coroutineScope = rememberCoroutineScope()

    // 编辑模式：连接列表带 connId 进入时，用已有连接回填表单
    val editingConnection = remember(connectionId) {
        connectionId?.let { ftpListViewModel.getConnectionById(it) }
    }

    // 用户输入状态 - 注意 FTP 需要服务器地址和端口
    val serverField = remember(connectionId) { TextFieldState(editingConnection?.ip ?: "") } // 服务器地址
    val portField = remember(connectionId) { TextFieldState((editingConnection?.port ?: 21).toString()) } // FTP 端口，默认 21
    val usernameField = remember(connectionId) { TextFieldState(editingConnection?.username ?: "") }
    val passwordField = remember(connectionId) { TextFieldState(editingConnection?.password ?: "") }
    val aliasNameField = remember(connectionId) { TextFieldState(editingConnection?.name ?: "") } // 连接别名
    val shareNameField = remember(connectionId) { TextFieldState(editingConnection?.shareName ?: "") } // FTP 共享文件夹名称

    // 用于控制键盘
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current

    fun readConnection(): FTPConnection? {
        keyboardController?.hide()
        val server = serverField.text.toString()
        val shareName = shareNameField.text.toString()
        val aliasName = aliasNameField.text.toString()
        if (!Tools.validateConnectionParams(server, shareName, aliasName)) return null
        val port = portField.text.toString().ifEmpty { "21" }.toIntOrNull()
        if (port == null || port !in 1..65535) {
            toastState.show(context.getString(R.string.ui_label_smb_port_invalid), coroutineScope)
            return null
        }
        return FTPConnection(
            id = editingConnection?.id ?: UUID.randomUUID().toString(),
            name = aliasName.ifBlank { context.getString(R.string.ui_label_unnamed_ftp_connection) },
            ip = server,
            username = usernameField.text.toString(),
            password = passwordField.text.toString(),
            shareName = shareName,
            port = port
        )
    }

    ConnectionForm(
        protocol = RemoteProtocol.FTP,
        editing = editingConnection != null,
        status = connectionStatus,
        fields = ConnectionFields(
            server = serverField,
            alias = aliasNameField,
            port = portField,
            share = shareNameField,
            username = usernameField,
            password = passwordField,
        ),
        onTest = test@ {
            val connection = readConnection() ?: return@test
            ftpConViewModel.connectToFTP(
                connection.ip, connection.port, connection.username, connection.password, connection.shareName
            )
        },
        onSave = save@ {
            val newConnection = readConnection() ?: return@save
            val editing = editingConnection
            if (editing != null) {
                // 别名以外的连接参数有变化才需要重新测试。
                val networkChanged = newConnection.copy(name = editing.name) != editing
                if (networkChanged && !ftpConViewModel.isConnected()) {
                    toastState.show(context.getString(R.string.ui_label_save_after_successful_connection), coroutineScope)
                    return@save
                }
                ftpListViewModel.updateConnection(newConnection)
                toastState.show(context.getString(R.string.ui_label_ftp_connection_saved), coroutineScope)
                mainNavController.popBackStack()
            } else if (ftpConViewModel.isConnected()) {
                if (ftpListViewModel.addConnection(newConnection)) {
                    toastState.show(context.getString(R.string.ui_label_ftp_connection_saved), coroutineScope)
                } else {
                    toastState.show(context.getString(R.string.ui_label_save_failed_connection_exists), coroutineScope)
                }
            } else {
                toastState.show(context.getString(R.string.ui_label_save_after_successful_connection), coroutineScope)
            }
        },
        onDisconnect = {
            keyboardController?.hide()
            ftpConViewModel.disconnectFTP()
        },
        files = fileList,
        currentPath = if (currentPath.startsWith("/")) currentPath else "/$currentPath",
    ) { item ->
        val name = item.name ?: return@ConnectionForm
        ConnectionFileRow(name, item.isDirectory, item.size, enabled = ftpConViewModel.isConnected()) {
            if (item.isDirectory) {
                val newPath = if (currentPath.isEmpty()) name else "$currentPath/$name"
                ftpConViewModel.listFiles(newPath)
            } else {
                toastState.show(context.getString(R.string.ui_label_http_file_clicked, name), coroutineScope)
            }
        }
    }
    MzToast(state = toastState)
}
