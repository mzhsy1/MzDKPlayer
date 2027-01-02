package org.mz.mzdkplayer.ui.screen.nfs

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
import org.mz.mzdkplayer.data.model.NFSConnection
import org.mz.mzdkplayer.tool.Tools
import org.mz.mzdkplayer.tool.logic.FileBrowserLogic
import org.mz.mzdkplayer.tool.server.RemoteProtocol
import org.mz.mzdkplayer.ui.screen.common.ConnectionFields
import org.mz.mzdkplayer.ui.screen.common.ConnectionFileRow
import org.mz.mzdkplayer.ui.screen.common.ConnectionForm
import org.mz.mzdkplayer.ui.screen.common.showToast
import org.mz.mzdkplayer.viewmodel.NFSConViewModel
import org.mz.mzdkplayer.viewmodel.NFSListViewModel

/**
 * NFS 连接与文件浏览界面
 */
@Composable
fun NFSConScreen(
    mainNavController: NavHostController,
    connectionId: String? = null,
    nfsListViewModel: NFSListViewModel
) {
    // 使用 NFS 的 ViewModel
    val nfsConViewModel: NFSConViewModel = viewModel()

    // UI 状态由 ViewModel 管理
    val connectionStatus by nfsConViewModel.connectionStatus.collectAsState()
    val fileList by nfsConViewModel.fileList.collectAsState()
    val currentPath by nfsConViewModel.currentPath.collectAsState()

    // 编辑模式：连接列表带 connId 进入时，用已有连接回填表单
    val editingConnection = remember(connectionId) {
        connectionId?.let { nfsListViewModel.getConnectionById(it) }
    }

    // 用户输入状态 - NFS 需要服务器地址和导出路径
    val serverAddressField = remember(connectionId) { TextFieldState(editingConnection?.serverAddress ?: "") } // NFS 服务器地址
    val shareNameField = remember(connectionId) { TextFieldState(editingConnection?.shareName ?: "") } // NFS 导出路径
    val aliasNameField = remember(connectionId) { TextFieldState(editingConnection?.name ?: "") } // 连接别名

    // 用于控制键盘
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current

    fun readConnection(id: String? = null): NFSConnection? {
        keyboardController?.hide()
        val serverAddress = serverAddressField.text.toString()
        val shareName = shareNameField.text.toString()
        val aliasName = aliasNameField.text.toString()
        if (!Tools.validateConnectionParams(serverAddress, shareName, aliasName)) return null
        return NFSConnection(
            id = id ?: UUID.randomUUID().toString(),
            name = aliasName.ifBlank { context.getString(R.string.ui_label_unnamed_nfs_connection) },
            serverAddress = serverAddress,
            shareName = shareName
        )
    }

    ConnectionForm(
        protocol = RemoteProtocol.NFS,
        editing = editingConnection != null,
        status = connectionStatus,
        fields = ConnectionFields(
            server = serverAddressField,
            alias = aliasNameField,
            share = shareNameField,
        ),
        onTest = test@ {
            val connection = readConnection() ?: return@test
            nfsConViewModel.connectToNFS(connection, true)
        },
        onSave = save@ {
            val newConnection = readConnection(editingConnection?.id) ?: return@save
            val editing = editingConnection
            if (editing != null) {
                val networkChanged = newConnection.serverAddress != editing.serverAddress ||
                        newConnection.shareName != editing.shareName
                if (networkChanged && !nfsConViewModel.isConnected()) {
                    showToast(context, context.getString(R.string.ui_label_save_after_successful_connection))
                    return@save
                }
                nfsListViewModel.updateConnection(newConnection)
                showToast(context, context.getString(R.string.ui_label_nfs_connection_saved))
                mainNavController.popBackStack()
            } else if (nfsConViewModel.isConnected()) {
                if (nfsListViewModel.addConnection(newConnection)) {
                    showToast(context, context.getString(R.string.ui_label_nfs_connection_saved))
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
            nfsConViewModel.disconnectNfs()
        },
        files = remember(fileList) { fileList.filterNot { FileBrowserLogic.isHiddenDirEntry(it.name) } },
        currentPath = currentPath,
    ) { item ->
        val name = item.name ?: return@ConnectionForm
        val directory = item.isDirectory
        ConnectionFileRow(
            name = name,
            directory = directory,
            size = if (directory) null else item.lengthEx(),
            enabled = nfsConViewModel.isConnected(),
        ) {
            if (directory) {
                nfsConViewModel.navigateToSubdirectory(name)
            } else {
                showToast(context, context.getString(R.string.ui_label_http_file_clicked, name))
            }
        }
    }
}
