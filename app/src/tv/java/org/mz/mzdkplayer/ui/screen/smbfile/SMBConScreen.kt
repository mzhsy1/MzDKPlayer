package org.mz.mzdkplayer.ui.screen.smbfile

import android.util.Log
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import java.util.UUID
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.model.FileConnectionStatus
import org.mz.mzdkplayer.data.model.SMBConnection
import org.mz.mzdkplayer.tool.Tools
import org.mz.mzdkplayer.tool.logic.FileBrowserLogic
import org.mz.mzdkplayer.tool.server.RemoteProtocol
import org.mz.mzdkplayer.ui.screen.common.ConnectionFields
import org.mz.mzdkplayer.ui.screen.common.ConnectionFileRow
import org.mz.mzdkplayer.ui.screen.common.ConnectionForm
import org.mz.mzdkplayer.ui.screen.common.showToast
import org.mz.mzdkplayer.viewmodel.SMBConViewModel
import org.mz.mzdkplayer.viewmodel.SMBConfig
import org.mz.mzdkplayer.viewmodel.SMBListViewModel

/**
 * SMB连接界面
 */
@Composable
fun SMBConScreen(
    mainNavController: NavHostController,
    connectionId: String? = null,
    smbListViewModel: SMBListViewModel = viewModel()
) {
    val viewModel: SMBConViewModel = viewModel()
    // 编辑模式：连接列表带 connId 进入时，用已有连接回填表单
    val editingConnection = remember(connectionId) {
        connectionId?.let { smbListViewModel.getConnectionById(it) }
    }
    val ipField = remember(connectionId) { TextFieldState(editingConnection?.ip ?: "192.168.1.2") }
    val portField = remember(connectionId) { TextFieldState(editingConnection?.port?.toString().orEmpty()) }
    val usernameField = remember(connectionId) { TextFieldState(editingConnection?.username ?: "") }
    val passwordField = remember(connectionId) { TextFieldState(editingConnection?.password ?: "") }
    val shareNameField = remember(connectionId) { TextFieldState(editingConnection?.shareName ?: "") }
    val aliasNameField = remember(connectionId) { TextFieldState(editingConnection?.name ?: "电影") }
    val keyboardController = LocalSoftwareKeyboardController.current
    val connectionStatus by viewModel.connectionStatus.collectAsState()
    val fileList by viewModel.fileList.collectAsState()
    val context = LocalContext.current

    fun readConfig(): SMBConfig? {
        val smbPort = FileBrowserLogic.parseSmbPort(portField.text.toString())
        if (smbPort == null) {
            showToast(context, context.getString(R.string.ui_label_smb_port_invalid))
            return null
        }
        val server = ipField.text.toString().trim()
        val share = FileBrowserLogic.normalizeSmbShareName(shareNameField.text.toString())
        if (!Tools.validateSMBConnectionParams(server, share, aliasNameField.text.toString())) return null
        return SMBConfig(server, share, "/", usernameField.text.toString(), passwordField.text.toString(), smbPort)
    }

    ConnectionForm(
        protocol = RemoteProtocol.SMB,
        editing = editingConnection != null,
        status = connectionStatus,
        fields = ConnectionFields(
            server = ipField,
            alias = aliasNameField,
            port = portField,
            share = shareNameField,
            username = usernameField,
            password = passwordField,
        ),
        onTest = test@ {
            val connectionConfig = readConfig() ?: return@test
            viewModel.connectToSMB(connectionConfig, test = true)
        },
        onSave = save@ {
            val connectionConfig = readConfig() ?: return@save

            val connection = SMBConnection(
                id = editingConnection?.id ?: UUID.randomUUID().toString(),
                name = aliasNameField.text.toString().ifBlank { context.getString(R.string.ui_label_unnamed_smb_connection) },
                ip = connectionConfig.server,
                username = connectionConfig.username,
                password = connectionConfig.password,
                shareName = connectionConfig.share,
                port = connectionConfig.port,
            )

            val tested = connectionStatus is FileConnectionStatus.FilesLoaded &&
                viewModel.isConnectedTo(connectionConfig)
            val editing = editingConnection
            if (editing != null) {
                // 编辑模式：只改了别名这类非连接信息时，不必重新测试连接
                val networkChanged = connectionConfig.server != editing.ip ||
                        connectionConfig.port != editing.effectivePort ||
                        connectionConfig.username != editing.username ||
                        connectionConfig.password != editing.password ||
                        connectionConfig.share != editing.shareName
                if (networkChanged && !tested) {
                    showToast(context, context.getString(R.string.ui_label_save_after_successful_connection))
                    return@save
                }
                smbListViewModel.updateConnection(connection)
                showToast(context, context.getString(R.string.ui_label_connection_saved))
                mainNavController.popBackStack()
            } else if (tested) {
                if (smbListViewModel.addConnection(connection)) {
                    showToast(context, context.getString(R.string.ui_label_added_successfully))
                } else {
                    showToast(
                        context,
                        context.getString(R.string.ui_label_save_failed_connection_exists)
                    )
                }
            } else {
                showToast(context, context.getString(R.string.ui_label_save_after_successful_connection))
            }
        },
        onDisconnect = {
            keyboardController?.hide()
            Log.i("SMBCON", "断开连接")
            viewModel.disconnectSMB()
        },
        files = fileList,
    ) { item ->
        ConnectionFileRow(item.name, item.isDirectory, item.fileSize) {}
    }
}
